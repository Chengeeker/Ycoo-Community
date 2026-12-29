package ycoo.net.php

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import dev.chengeeker.refresh.ReadingRefresh
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import dev.chengeeker.glass.customOptics
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ThreadPage(site:Site,nav:Nav,tid:String) {
    var posts by remember {mutableStateOf(emptyList<JSONObject>())};var thread by remember {mutableStateOf(JSONObject())};var fid by remember {mutableStateOf("")}
    var purchaseRequired by remember {mutableStateOf(false)};var busy by remember {mutableStateOf(false)};var error by remember {mutableStateOf("")};var retryRefresh by remember {mutableStateOf(false)};var page by remember {mutableIntStateOf(0)};var more by remember {mutableStateOf(true)}
    val scope=rememberCoroutineScope();val ticket=site.epoch;val state=rememberLucentListState();val clipboard=LocalClipboardManager.current;val context=LocalContext.current
    var pulling by remember(tid) { mutableStateOf(false) }
    // 胶囊的玻璃采样源：列表内容层，供 kyant drawBackdrop 实时折射。
    val conversation=rememberLayerBackdrop()
    // 底部「说点什么」弹 RedNote 式编辑条；帖子里的「引用回复」仍走整页编辑器。
    var replySheet by remember(tid) { mutableStateOf<String?>(null) }
    suspend fun load(refresh:Boolean=false, fromPull:Boolean=false) {
        if(busy)return;busy=true;pulling=fromPull;error=""
        try {coroutineScope {
            val p=if(refresh)1 else page+1
            val supplemental=async {try {site.request("/forum.php?mod=viewthread&tid=$tid&page=$p&mobile=2")}catch(e:Exception){if(e is CancellationException)throw e;null}}
            val query=mapOf("tid" to tid,"page" to "$p")
            val v=site.api("viewthread",if(refresh)query+("_session" to System.nanoTime().toString())else query)
            val nextThread=v.optJSONObject("thread")
            require(nextThread?.optString("tid")==tid){"站点返回的帖子与当前主题不匹配"}
            val batch=v.optJSONArray("postlist")?.objects().orEmpty()
            val requiresPurchase=v.optString("forum_threadpay")=="1"
            val html=withTimeoutOrNull(800){supplemental.await()};if(html==null)supplemental.cancel()else withContext(Dispatchers.Default){enrichThreadPosts(batch,html,!requiresPurchase)}
            site.assertEpoch(ticket);thread=nextThread;fid=v.optString("fid",thread.optString("fid"))
            if(p==1)purchaseRequired=requiresPurchase
            posts=((if(refresh)emptyList()else posts)+batch).distinctBy {it.optString("pid")};page=p;more=p*v.optInt("ppp",20)<thread.optInt("replies")+1
            site.remember(Topic(tid,thread.text("subject"),thread.text("author"),thread.optString("authorid"),fid=fid))
        }}catch(e:Exception){if(e is CancellationException)throw e;retryRefresh=refresh;error=e.message ?: "加载失败"}finally{busy=false;pulling=false}
    }
    fun compose(post:JSONObject?=null) {
        if(!site.loggedIn){nav.loginThen("editor:$fid:$tid:${post?.optString("pid").orEmpty()}");return};val pid=post?.optString("pid").orEmpty()
        if(post!=null)nav.titles["quote:$pid"]="引用 ${post.text("author")} · ${post.optString("number",post.optString("position"))} 楼"
        nav.open("editor:$fid:$tid:$pid")
    }
    LaunchedEffect(tid,nav.revisions["thread:$tid"]){load(posts.isNotEmpty())}
    val density=LocalDensity.current;val threshold=with(density){350.dp.toPx()}
    LaunchedEffect(state,posts.size,more,busy,error,site.settingsRevision){if(posts.isNotEmpty()&&more&&!busy&&error.isEmpty()&&site.prefs.getBoolean("autoReplies",true))snapshotFlow {
        val last=state.layoutInfo.visibleItemsInfo.lastOrNull();state.isScrollInProgress&&last!=null&&last.index>=state.layoutInfo.totalItemsCount-2&&last.offset+last.size-state.layoutInfo.viewportEndOffset<threshold
    }.distinctUntilChanged().collect {if(it)load()}}
    PageActions(nav) {
        IconButton(onClick=tap {if(!site.loggedIn)nav.open("login")else site.run {site.syncSession();site.api("favthread",mapOf("id" to tid,"favoritesubmit" to "true"),mapOf("formhash" to site.formhash,"description" to ""));site.status="已收藏到源社区"}}){Icon(Icons.Outlined.BookmarkBorder,"收藏")}
        var menu by remember {mutableStateOf(false)}
        Box {IconButton(onClick=tap {menu=true}){Icon(Icons.Rounded.MoreVert,"更多操作")}
            SiteActionMenu(site, menu, { menu = false }) {
            listOf("复制链接","在原站查看","分享帖子","网页查找","电脑版").forEachIndexed {i,label->DropdownMenuItem(text={Text(label)},onClick={menu=false;val url="$ORIGIN/thread-$tid-1-1.html";when(i){0->{clipboard.setText(AnnotatedString(url));site.status="链接已复制"};2->context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url),"分享帖子"));else->nav.open("web:$url?mobile=${if(i==4)"no"else"2"}${if(i==3)"#compose-find"else""}")}})}
        }}
    }
    // Box：列表铺满整页，胶囊浮在内容之上，才能折射到背后的文字与图片。
    // 若用 Column + weight，底栏会占一块独立区域，玻璃背后永远只有背景色，就变成普通底栏了。
    Box(Modifier.fillMaxSize()) {
        val active = LocalPageActive.current
        ReadingRefresh(
            isRefreshing = pulling,
            onRefresh = tap { scope.launch { load(refresh=true, fromPull=true) } },
            modifier = Modifier.fillMaxSize(),
            topInset = LocalPageTop.current,
            failed = error.isNotEmpty(),
            enabled = active && !busy,
            resetKey = if (active) tid else null,
        ) {
            if(posts.isEmpty()&&busy&&!pulling)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
            // 底部预留胶囊高度（含三键导航栏）+ 呼吸空间，滚到底时内容不会从胶囊底下穿过去。
            else LazyColumn(state=state,modifier=Modifier.smoothFeedTail(state).layerBackdrop(conversation),contentPadding=PaddingValues(start=12.dp,top=LocalPageTop.current+12.dp,end=12.dp,bottom=124.dp),verticalArrangement=Arrangement.Top) {
                item {Column(Modifier.padding(start=4.dp,end=4.dp,bottom=16.dp)) {
                    Text(thread.text("subject"),style=MaterialTheme.typography.headlineSmall.copy(fontWeight=FontWeight.SemiBold));Spacer(Modifier.height(12.dp));Text("${thread.text("views")} 阅读 · ${thread.text("replies")} 回复",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }}
                itemsIndexed(posts,key={_,p->p.optString("pid")}){i,p->OriginalCard(Modifier.fillMaxWidth().padding(bottom=12.dp),16.dp,elevation=0.dp){Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min=72.dp).clickable(onClick=tap{nav.open("profile:${p.optString("authorid")}")}),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.width(40.dp)){SiteAvatar(p.optString("authorid"),p.text("author"))};Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)){
                            // 等级徽标跟在名字后面，颜色取网页端样式；没有等级就不显示。
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(p.text("author"),fontSize=15.sp,lineHeight=20.25.sp,fontWeight=FontWeight.SemiBold)
                                p.text("displayLevel").takeIf{it.isNotEmpty()}?.let{lv->
                                    Spacer(Modifier.width(6.dp))
                                    val levelColor=runCatching{Color(android.graphics.Color.parseColor(p.optString("displayLevelColor")))}
                                        .getOrDefault(Color(0xffff9900))
                                    Text(lv,Modifier.background(levelColor,RoundedCornerShape(4.dp)).padding(horizontal=4.dp,vertical=1.dp),
                                        style=MaterialTheme.typography.labelSmall.copy(lineHeight=13.2.sp),
                                        color=if(levelColor.luminance()>.179f)Color.Black else Color.White)
                                }
                            }
                            Text("${p.text("dateline")} · ${p.optString("number",p.optString("position","${i+1}"))} 楼"+listOf("displayCategory").map{p.text(it)}.filter{it.isNotEmpty()}.joinToString("",transform={" · $it"}),fontSize=12.5.sp,lineHeight=17.5.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick=tap{compose(p)}){Icon(Icons.Outlined.Reply,"引用回复")}
                    }
                    val locked=purchaseRequired&&p.optString("first")=="1"
                    val body=remember(p,locked){forumPostHtml(p,locked)}
                    if(body.isNotBlank()){Spacer(Modifier.height(8.dp));Body(body,nav)}
                    if(locked) {
                        Spacer(Modifier.height(8.dp))
                        val price=thread.text("price").takeIf {(it.toIntOrNull() ?: 0)>0}
                        val count=p.optString("displayPayCount")
                        SectionCard {
                            Column(Modifier.padding(12.dp)) {
                                Text(listOfNotNull(count.takeIf(String::isNotBlank),price?.let{"支付 $it 星币后可浏览"} ?: "购买后可浏览").joinToString(" · "),style=MaterialTheme.typography.bodyMedium)
                                TextButton(
                                    enabled=!busy,
                                    modifier=Modifier.align(Alignment.End),
                                    onClick=tap {
                                        if(site.loggedIn)nav.open("native:$ORIGIN/forum.php?mod=misc&action=pay&tid=$tid&mobile=2")
                                        else nav.loginThen("thread:$tid")
                                    }
                                ) {Icon(Icons.Outlined.Lock,null);Spacer(Modifier.width(8.dp));Text(if(site.loggedIn)"购买主题"else"登录后购买")}
                            }
                        }
                    }
                    if(p.optString("displayCopyright").isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Body(p.optString("displayCopyright"),nav)
                    }
                    if(hasForumFileAttachment(p,locked))TextButton(onClick=tap{nav.open("web:$ORIGIN/forum.php?mod=redirect&goto=findpost&ptid=$tid&pid=${p.optString("pid")}&mobile=2")}){Icon(Icons.Rounded.Attachment,null);Text("查看原站附件")}
                }}}
                if(error.isNotEmpty())item{Failure(error,{scope.launch{load(retryRefresh)}})}
                item {Box(Modifier.fillMaxWidth().padding(12.dp),contentAlignment=Alignment.Center){if(pulling)Unit else if(busy)CircularProgressIndicator()else if(more)TextButton(onClick={scope.launch{load()}}){Text("加载更多回复")}else Text("已显示全部可见内容",style=MaterialTheme.typography.bodySmall)}}
            }
        }
        // RedNote 式双胶囊：浮在列表之上，左侧长胶囊进回复，右侧四个动作。
        ThreadActionBar(site,nav,tid,thread,{if(!site.loggedIn)nav.loginThen("thread:$tid") else replySheet=""},{scope.launch{state.animateScrollToItem(1)}},conversation,Modifier.align(Alignment.BottomCenter))
    }
    replySheet?.let{quote->
        Box(Modifier.fillMaxSize()){
            Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.scrim.copy(alpha=.35f)).clickable(enabled=true,interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null){replySheet=null})
            Column(Modifier.align(Alignment.BottomCenter)){ReplyEditorSheet(site,nav,fid,tid,quote,onDismiss={replySheet=null})}
        }
    }
}

@Composable fun ThreadActionBar(site:Site,nav:Nav,tid:String,thread:JSONObject,compose:()->Unit,comments:()->Unit,conversation:LayerBackdrop?=null,modifier:Modifier=Modifier) {
    val scope=rememberCoroutineScope();val context=LocalContext.current
    val dark=LocalDark.current
    // 与底部导航栏同一套液态玻璃：受「液态玻璃」设置控制，复用 kyant drawBackdrop + customOptics。
    val liquid=site.prefs.getBoolean("liquidGlass",false)
    val translucent=site.prefs.getBoolean("translucentNavigationGlass",false)
    val custom=dev.chengeeker.glass.currentGlass()
    val glass=android.os.Build.VERSION.SDK_INT>=33&&liquid&&conversation!=null
    val density=LocalDensity.current
    val colors=MaterialTheme.colorScheme
    @Composable fun Capsule(modifier:Modifier,content:@Composable ()->Unit)=Surface(modifier,shape=RoundedCornerShape(24.dp),
        color=if(glass)Color.Transparent else if(dark)Color(0xFF262626) else colors.surfaceContainerHighest.copy(alpha=.92f),
        border=if(glass)null else BorderStroke(.6.dp,colors.outlineVariant.copy(alpha=if(dark).2f else .35f)),
        shadowElevation=if(glass)0.dp else 2.dp){Box{content()}}
    if(glass){
        val src=conversation!!
        val clear=translucent||custom!=null
        // 与 NavigationGlassMaterial/BackdropNavigation 相同的光学与着色：半透明着色，不是实心块。
        val tint=(if(dark)Color.Black else if(clear)Color(0xFFF5F5F5) else Color.White)
            .copy(alpha=if(!clear).75f else if(dark).4f else .42f)
        val shapes=remember{density.density}
        Box(modifier.fillMaxWidth().navigationBarsPadding().padding(top=6.dp).galleryChromeFade(LocalBackdrop.current)){
        Row(Modifier.fillMaxWidth().padding(start=14.dp,end=14.dp,bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
            // 左侧长胶囊 = 回复；右侧 = 点赞 / 评论 / 收藏 / 分享。
            val glassCapsule: @Composable (Modifier, @Composable ()->Unit)->Unit = { m, content ->
                Box(m.clip(RoundedCornerShape(24.dp)).drawBackdrop(
                    backdrop=src,
                    shape={RoundedCornerShape(24.dp)},
                    effects={
                        if(custom!=null) customOptics(custom)
                        else { blur(2.dp.toPx()); lens(24.dp.toPx(),24.dp.toPx()) }
                    },
                    highlight={ com.kyant.backdrop.highlight.Highlight.Default.copy(alpha=if(dark).35f else .65f) },
                    shadow=null,
                    onDrawSurface={ drawRect(tint) },
                )){content()}
            }
            glassCapsule(Modifier.weight(9f).height(44.dp).clickable(onClick=tap(compose))){
        Row(Modifier.fillMaxSize().padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Rounded.Edit,"回复",Modifier.size(18.dp),tint=colors.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text("说点什么…",style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
        }
    }
            glassCapsule(Modifier.weight(12f).height(44.dp)){
        Row(Modifier.fillMaxSize()){
            listOf(
                Icons.Rounded.ThumbUp to "点赞",
                Icons.Outlined.ChatBubbleOutline to "评论",
                Icons.Rounded.StarBorder to "收藏",
                Icons.Rounded.Share to "分享",
            ).forEachIndexed {i,(icon,label)->
                Column(Modifier.weight(1f).fillMaxHeight().clickable(onClick=tap{
                    when(i){
                        0->scope.launch{if(!site.loggedIn){nav.open("login");return@launch}
                            try{site.syncSession();site.api("threadrecommend" ,mapOf("tid" to tid),null);site.status="已点赞"}catch(e:Exception){if(e is CancellationException)throw e;site.status=e.message ?: "点赞失败"}}
                        1->comments()
                        2->if(!site.loggedIn)nav.open("login")else site.run{site.syncSession();site.api("favthread",mapOf("id" to tid,"favoritesubmit" to "true"),mapOf("formhash" to site.formhash,"description" to ""));site.status="已收藏到源社区"}
                        else->{
                            val url="$ORIGIN/thread-$tid-1-1.html"
                            runCatching{context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url),"分享帖子"))}.onFailure{site.status="无法打开系统分享"}
                        }
                    }
                }).padding(horizontal=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Icon(icon,label,Modifier.size(20.dp),tint=colors.onSurfaceVariant)
                    Text(when(i){0->thread.optString("recommends","0");1->thread.optString("replies","0");else->""},fontSize=9.sp,lineHeight=10.sp,color=colors.onSurfaceVariant,maxLines=1)
                }
            }
        }
    }
        }
        }
        return
    }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(top=6.dp).galleryChromeFade(LocalBackdrop.current)){
    Row(Modifier.fillMaxWidth().padding(start=14.dp,end=14.dp,bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
        // 左侧长胶囊 = 回复；右侧 = 点赞 / 评论 / 收藏 / 分享。
        Capsule(Modifier.weight(9f).height(44.dp).clickable(onClick=tap(compose))){
            Row(Modifier.fillMaxSize().padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Rounded.Edit,"回复",Modifier.size(18.dp),tint=colors.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text("说点什么…",style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
            }
        }
        Capsule(Modifier.weight(12f).height(44.dp)){
            Row(Modifier.fillMaxSize()){
                listOf(
                    Icons.Rounded.ThumbUp to "点赞",
                    Icons.Outlined.ChatBubbleOutline to "评论",
                    Icons.Rounded.StarBorder to "收藏",
                    Icons.Rounded.Share to "分享",
                ).forEachIndexed {i,(icon,label)->
                    Column(Modifier.weight(1f).fillMaxHeight().clickable(onClick=tap{
                        when(i){
                            0->scope.launch{if(!site.loggedIn){nav.open("login");return@launch}
                                try{site.syncSession();site.api("threadrecommend" ,mapOf("tid" to tid),null);site.status="已点赞"}catch(e:Exception){if(e is CancellationException)throw e;site.status=e.message ?: "点赞失败"}}
                            1->comments()
                            2->if(!site.loggedIn)nav.open("login")else site.run{site.syncSession();site.api("favthread",mapOf("id" to tid,"favoritesubmit" to "true"),mapOf("formhash" to site.formhash,"description" to ""));site.status="已收藏到源社区"}
                            else->{
                                val url="$ORIGIN/thread-$tid-1-1.html"
                                runCatching{context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url),"分享帖子"))}.onFailure{site.status="无法打开系统分享"}
                            }
                        }
                    }).padding(horizontal=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Icon(icon,label,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(when(i){0->thread.optString("recommends","0");1->thread.optString("replies","0");else->""},fontSize=9.sp,lineHeight=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                    }
                }
            }
        }
    }
    }
}
