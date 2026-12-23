package ycoo.net.php

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

fun isImageUrl(raw:String)=link(raw)?.encodedPath?.contains(Regex("\\.(png|jpe?g|gif|webp|avif|bmp)$",RegexOption.IGNORE_CASE))==true
fun isVideoUrl(raw:String)=link(raw)?.encodedPath?.contains(Regex("\\.(mp4|m3u8|webm|mov|m4v|mkv)$",RegexOption.IGNORE_CASE))==true
fun isDownloadUrl(raw:String):Boolean {val u=link(raw) ?: return false;return u.queryParameter("mod")=="attachment"||u.encodedPath.contains(Regex("\\.(apk|zip|7z|rar|epub|mobi|azw3|pdf)$",RegexOption.IGNORE_CASE))}
/** legado://import/{path}?src={url} 是「阅读」系列 App 的一键导入深链，path 决定导入成书源还是订阅源。 */
internal fun importDeepLink(source:String,rss:Boolean=false):String =
    "legado://import/"+(if(rss)"rssSource" else "bookSource")+"?src="+java.net.URLEncoder.encode(source,"UTF-8")

/** 帖子里的 href 本身就是深链时，沿用作者指的目标类型；返回 null 表示这不是深链。 */
internal fun sourceSchemeRss(raw:String):Boolean? {
    val text=raw.trim()
    if(!Regex("^(legado|yuedu|yueda)://",RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
    return Regex("rss",RegexOption.IGNORE_CASE).containsMatchIn(text.substringAfter("://import/",text))
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LinkDialogs(site:Site,nav:Nav) {
    val context=LocalContext.current;val clipboard=LocalClipboardManager.current;var queued by remember{mutableStateOf<String?>(null)}
    fun enqueue(raw:String){try{val u=link(raw) ?: error("下载链接无效");val name=android.webkit.URLUtil.guessFileName(u.toString(),null,null).replace(Regex("[/\\\\]"),"_").take(180)
        val request=DownloadManager.Request(Uri.parse(u.toString())).setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name)
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request);site.status="已加入系统下载队列，请在通知栏查看进度"
    }catch(_:Exception){site.status="无法启动下载，请尝试浏览器下载"}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){allowed->queued?.let{if(allowed)enqueue(it)else site.status="未授予下载目录权限"};queued=null}
    nav.download?.let{url->OriginalDialog(onDismissRequest={nav.download=null},title={Text("下载文件")},text={Text("选择系统下载或浏览器下载。需要登录权限的附件可在浏览器中完成验证。")},dismissButton={Row{TextButton(onClick={nav.download=null;clipboard.setText(AnnotatedString(url))}){Text("复制链接")};TextButton(onClick={nav.download=null;nav.open("web:$url")}){Text("浏览器")}}},confirmButton={Button(onClick={nav.download=null;if(Build.VERSION.SDK_INT<29&&context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){queued=url;permission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)}else enqueue(url)}){Text("系统下载")}})}
    nav.external?.let{url->OriginalBottomSheet(onDismissRequest={nav.external=null}){Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start=24.dp,end=24.dp,bottom=24.dp)){
        Text("即将离开源社区",style=MaterialTheme.typography.titleLarge);Spacer(Modifier.height(12.dp));Text("此链接指向外部网站，请确认访问地址。");Spacer(Modifier.height(12.dp));SelectionContainer{Text(url)};Spacer(Modifier.height(20.dp))
        Button(onClick={nav.external=null;if(isDownloadUrl(url))nav.download=url else nav.open("web:$url")},modifier=Modifier.fillMaxWidth()){Text("继续访问")};Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){OutlinedButton(onClick={nav.external=null;clipboard.setText(AnnotatedString(url));site.status="链接已复制"},modifier=Modifier.weight(1f)){Text("复制链接")};OutlinedButton(onClick={nav.external=null;nav.open("web:$url")},modifier=Modifier.weight(1f)){Text("浏览器打开")}}
    }}}
    nav.importSource?.let{raw->SourceImportSheet(site,nav,raw,{nav.importSource=null})}
}

/**
 * 书源/订阅源导入面板：站点网盘插件在网页端用弹窗处理这类 JSON，原生正文没有对应实现，
 * 于是这里补上「复制链接」与「一键导入到阅读」，不再让链接落到「社区服务」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SourceImportSheet(site:Site,nav:Nav,raw:String,dismiss:()->Unit,state:SheetState?=null) {
    val context=LocalContext.current;val clipboard=LocalClipboardManager.current
    // 深链本身可以直接交给系统；普通 https 地址先按书源处理，用户可切到订阅源。
    val direct=sourceSchemeRss(raw)
    val url=when {
        direct!=null -> Regex("""(?i)src=([^&]+)""").find(raw)?.groupValues?.get(1)?.let{Uri.decode(it)} ?: raw
        else -> raw
    }
    var rss by remember(raw){mutableStateOf(direct ?: false)}
    fun launch(target:String){runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(target)))}.onFailure{
        clipboard.setText(AnnotatedString(url));site.status="未找到可处理导入的应用，链接已复制，可在阅读的「网络导入」中粘贴"}}
    // 高度按内容自适应，最多到九成屏：内容短时不留大片空白，内容长时说明区滚动。
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    OriginalBottomSheet(onDismissRequest=dismiss,state=state){Column(Modifier.fillMaxWidth().heightIn(max=screenHeight * .85f).navigationBarsPadding().padding(start=24.dp,end=24.dp,bottom=24.dp)){
        Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){
            Text(if(rss)"导入订阅源" else "导入书源",style=MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Text("这是「阅读」可直接导入的 JSON 地址。已安装阅读时点「一键导入」会跳转并开始导入；没有安装可先复制链接，在书源管理里网络导入。",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp));Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceContainerHigh,modifier=Modifier.fillMaxWidth()){SelectionContainer{Text(url,Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall)}}
            Spacer(Modifier.height(16.dp))
        }
        // 两个选项互斥：选中态必须各自判断，否则会同时亮起或同时变暗。
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(selected=!rss,onClick={rss=false},label={Text("书源")})
            FilterChip(selected=rss,onClick={rss=true},label={Text("订阅源")})
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick={launch(importDeepLink(url,rss))},modifier=Modifier.fillMaxWidth()){Icon(Icons.Rounded.Download,null);Spacer(Modifier.width(8.dp));Text("一键导入到阅读")}
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            OutlinedButton(onClick={clipboard.setText(AnnotatedString(url));site.status="链接已复制";dismiss()},modifier=Modifier.weight(1f)){Text("复制链接")}
            OutlinedButton(onClick={dismiss();nav.open("web:$url")},modifier=Modifier.weight(1f)){Text("浏览器打开")}
        }
    }}
}
