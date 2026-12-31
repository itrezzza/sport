package com.example

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.ImageLoader
import coil.decode.GifDecoder
import com.example.data.model.*
import com.example.data.network.SportsRepository
import com.example.ui.viewmodel.SportsViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun digits(t:String) = SportsRepository.toPersianDigits(t)

@Composable
fun CrmChooser(game:MergedBroadcastGame, vm:SportsViewModel, fallback:@Composable ()->Unit) {
    val f by Crm.feed.collectAsStateWithLifecycle()
    val manual=Crm.servers(game,f)
    if(manual.isEmpty()) {
        if(game.sources.isNotEmpty()) fallback() else LaunchedEffect(game.key) { vm.dismissWatchChooser() }
        return
    }
    data class Choice(val priority:Int,val title:String,val play:()->Unit)
    val options=manual.map { s ->
        Choice(s.optInt("priority"),s.s("title")+" · "+s.s("quality")) {
            vm.playCrm(s,game.title)
        }
    } + game.sources.keys.map { src ->
        Choice(if(src==BroadcastSource.ANTEN) 100 else 200,src.titleFa) { vm.selectProgramFromChooser(game,src) }
    }
    AlertDialog(onDismissRequest=vm::dismissWatchChooser,title={Text(game.title)},
        text={Column(Modifier.verticalScroll(rememberScrollState())) {
            options.sortedBy { it.priority }.forEach { option ->
                OutlinedButton(onClick=option.play,modifier=Modifier.fillMaxWidth()) { Text(digits(option.title)) }
            }
        }},confirmButton={TextButton(onClick=vm::dismissWatchChooser){Text("بستن")}})
}

@Composable
fun CrmUpdate(vm:SportsViewModel) {
    val f by Crm.feed.collectAsStateWithLifecycle()
    val ctx=LocalContext.current
    val eligible=f.rows("updates").filter { it.optInt("versionCode")>BuildConfig.VERSION_CODE }
    val update=eligible.firstOrNull() ?: return
    val force=eligible.any { it.optBoolean("force") }
    var hide by remember(update.key,force) { mutableStateOf(false) }
    if(!hide) AlertDialog(onDismissRequest={if(!force) hide=true},
        title={Text("نسخه جدید "+digits(update.s("title")))}, text={Column{
            Text(update.s("body"))
            listOf("url" to "دانلود مستقیم","myket" to "مایکت","bazaar" to "کافه بازار")
                .filter { update.s(it.first).isNotBlank() }.forEach { (field,label) ->
                    Button(onClick={
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(update.s(field)))) }
                            .onFailure { vm.showToast("باز کردن پیوند ممکن نیست") }
                    },modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Text(label)}
                }
        }},
        confirmButton={},
        dismissButton={if(!force) TextButton(onClick={hide=true}) { Text("بعداً") }})
}

@Composable
fun CrmStrip(tab:AppTab,vm:SportsViewModel) {
    val f by Crm.feed.collectAsStateWithLifecycle()
    val playback by vm.broadcast.collectAsStateWithLifecycle()
    if(playback.isFullscreen) return
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val sections=mapOf("channels" to "شبکه‌ها","teams" to "تیم‌ها","standings" to "جدول","polls" to "نظرسنجی")
    var open by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    fun browse(link:String) {
        if(link.isNotEmpty()) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(link))) }
            .onFailure { vm.showToast("پیوند باز نشد") }
    }
    val promos=emptyList<JSONObject>()
    val groups=sections.filter { tab==AppTab.BROADCAST && f.rows(it.key).isNotEmpty() }
    if(promos.isNotEmpty() || groups.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            promos.forEach { p ->
                AsyncImage(model=p.s("image"),contentDescription=p.s("title"),
                    modifier=Modifier.size(160.dp,48.dp).clickable(enabled=p.s("url").isNotBlank()){browse(p.s("url"))})
            }
            groups.forEach { (k,t) -> AssistChip(onClick={open=k;feedback=""},label={Text(t)}) }
        }
    }
    if(open.isNotEmpty()) AlertDialog(onDismissRequest={open=""},title={Text(sections[open].orEmpty())},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            f.rows(open).forEach { item ->
                Column(Modifier.fillMaxWidth()) {
                    if(item.s("image").isNotBlank()) AsyncImage(item.s("image"),null,Modifier.height(60.dp))
                    Text(digits(item.s("title")),style=MaterialTheme.typography.titleMedium)
                    when(open) {
                        "channels","videos" -> TextButton(onClick={vm.playCrm(item,item.s("title"));open=""}) { Text("پخش") }
                        "standings" -> Text(digits(listOf("league" to "لیگ","rank" to "رتبه","played" to "بازی","wins" to "برد",
                            "draws" to "مساوی","losses" to "باخت","points" to "امتیاز").joinToString(" · ") { it.second+" "+item.s(it.first) }))
                        "teams" -> Text(item.s("league"))
                        "polls" -> {
                            val options=item.getJSONArray("options")
                            val votes=item.optJSONArray("votes")
                            for(index in 0 until options.length()) {
                                OutlinedButton(onClick={scope.launch {
                                    feedback=runCatching { Crm.vote(ctx,item.s("id"),index); "رأی ثبت شد" }
                                        .getOrElse { it.message ?: "خطای اتصال" }
                                }}) { Text(digits(options.getString(index)+" ("+(votes?.optInt(index) ?: 0)+")")) }
                            }
                            if(feedback.isNotEmpty()) Text(feedback)
                        }
                        else -> {
                            Text(item.s("body"))
                            if(item.s("url").isNotEmpty()) TextButton(onClick={browse(item.s("url"))}){ Text("مشاهده") }
                        }
                    }
                }
                HorizontalDivider()
            }
        }},confirmButton={TextButton(onClick={open=""}) { Text("بستن") }})
}

@Composable
fun CrmAdBanner(modifier:Modifier=Modifier,placement:String="broadcast") {
    val subscribed by Crm.subscriptionActive.collectAsStateWithLifecycle()
    if (subscribed) return
    val f by Crm.feed.collectAsStateWithLifecycle()
    val ctx=LocalContext.current
    val ad=f.rows("ads").firstOrNull { it.s("placement")==placement && it.s("image").isNotBlank() } ?: return
    val loader=remember(ctx){ImageLoader.Builder(ctx).components{add(GifDecoder.Factory())}.build()}
    AsyncImage(model=ad.s("image"),contentDescription=ad.s("title"),imageLoader=loader,
        contentScale=androidx.compose.ui.layout.ContentScale.Crop,
        modifier=modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp)
            .height(72.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .clickable(enabled=ad.s("url").isNotBlank()){
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(ad.s("url")))) }
            })
}
