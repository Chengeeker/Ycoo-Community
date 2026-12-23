package ycoo.net.php

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

/** 回复框顶部的一键短语：解锁隐藏内容时最常用的几句，点一下直接填入。 */
val replyShortcuts=listOf("看看隐藏","感谢分享","谢谢楼主分享","学习一下","支持一下")

/**
 * RedNote 式底部回复条：点「说点什么」从底部弹起，输入框聚焦、键盘同时出现。
 * 提交走 Discuz 的 sendreply 接口；成功后关闭并刷新帖子。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReplyEditorSheet(
    site:Site,
    nav:Nav,
    fid:String,
    tid:String,
    quote:String="",
    initialText:String="",
    onDismiss:()->Unit,
) {
    val owner=site.uid;val ticket=site.epoch
    val key="draft.$owner.thread-$tid.$quote"
    var message by remember{ mutableStateOf(site.prefs.getString("$key.message","" )!!.ifEmpty { initialText }) }
    var busy by remember{ mutableStateOf(false) }
    var failure by remember{ mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val focus=remember{FocusRequester()}
    val keyboard=LocalSoftwareKeyboardController.current

    fun save(){ if(owner==site.uid&&ticket==site.epoch) site.prefs.edit().putString("$key.message",message).apply() }
    fun send(){
        if(busy)return
        if(message.isBlank()){site.status="请填写回复内容";return}
        if(!site.loggedIn){save();onDismiss();nav.open("login");return}
        busy=true;failure=""
        scope.launch{
            try{
                site.assertEpoch(ticket)
                site.api("checkpost",mapOf("fid" to fid))
                val query=mutableMapOf("fid" to fid,"replysubmit" to "yes","tid" to tid)
                if(quote.isNotEmpty())query["repquote"]=quote
                site.api("sendreply",query,mapOf("formhash" to site.formhash,"message" to message))
                site.assertEpoch(ticket)
                site.prefs.edit().remove("$key.message").apply()
                site.status="回复成功";nav.invalidate("thread:$tid");onDismiss()
            }catch(e:Exception){
                if(e is CancellationException)throw e
                failure="${e.message}\n草稿已保留，可稍后重试。"
            }finally{busy=false}
        }
    }
    LaunchedEffect(Unit){ save(); focus.requestFocus(); keyboard?.show() }
    BackHandler(!busy){onDismiss()}

    Surface(Modifier.fillMaxWidth().imePadding(),shape=RoundedCornerShape(topStart=22.dp,topEnd=22.dp),color=MaterialTheme.colorScheme.surface){
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(top=12.dp,bottom=10.dp)){
            OriginalTextField(
                message,{message=it;save()},
                enabled=!busy,
                label={ if(quote.isNotEmpty()){Text(nav.titles["quote:$quote"] ?: "引用回复")} else null },
                placeholder={Text(if(quote.isEmpty())"说点什么…" else "回复这条评论…")},
                minLines=2,maxLines=5,
                modifier=Modifier.fillMaxWidth().focusRequester(focus),
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),
                keyboardActions=KeyboardActions(onSend={send()}),
                colors=originalFieldColors(),
            )
            // 快捷短语：点一下填入，不用手打就能解锁隐藏内容。
            LazyRow(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                items(replyShortcuts){phrase->
                    AssistChip(onClick=tap{ message=if(message.isBlank())phrase else message+phrase;save() },label={Text(phrase,fontSize=12.sp)})
                }
            }
            if(failure.isNotEmpty())Text(failure,Modifier.padding(horizontal=16.dp,vertical=4.dp),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=2.dp),verticalAlignment=Alignment.CenterVertically){
                val canSend=!busy&&message.isNotBlank()
                Spacer(Modifier.weight(1f))
                TextButton(onClick=tap(onDismiss),enabled=!busy){Text("取消")}
                Spacer(Modifier.width(8.dp))
                Button(onClick=tap(::send),enabled=canSend){Text(if(busy)"发送中…" else "发送")}
            }
        }
    }
}
