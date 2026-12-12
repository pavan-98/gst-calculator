package com.pavankalyan.gstcalc.ui

import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pavankalyan.gstcalc.data.AppViewModel
import kotlinx.coroutines.launch

private val TABS = listOf("GST", "Calculator", "Bill", "History")

@Composable
fun AppRoot(vm: AppViewModel) {
    val dark = when (vm.settings.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val activity = LocalContext.current as? ComponentActivity
    LaunchedEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT)
        else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    GstTheme(dark) {
        val c = LocalAppColors.current
        Box(Modifier.fillMaxSize().background(c.bg)) {
            if (vm.showSettings) {
                BackHandler { vm.showSettings = false }
                SettingsScreen(vm)
            } else {
                MainTabs(vm)
            }
        }
    }
}

@Composable
private fun MainTabs(vm: AppViewModel) {
    val c = LocalAppColors.current
    val pager = rememberPagerState(pageCount = { TABS.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(vm.requestedTab) {
        vm.requestedTab?.let {
            pager.animateScrollToPage(it)
            vm.requestedTab = null
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { vm.onTabLeft() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(c.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text("₹", color = c.onAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Text(
                "GST Calc", modifier = Modifier.padding(start = 10.dp).weight(1f), color = c.ink,
                fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp,
            )
            IconButton(onClick = { vm.showSettings = true }) {
                Icon(Icons.Outlined.Tune, contentDescription = "Settings", tint = c.ink)
            }
        }
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                TABS.forEachIndexed { i, label ->
                    val on = pager.currentPage == i
                    Column(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .selectable(selected = on, role = Role.Tab) { scope.launch { pager.animateScrollToPage(i) } },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                label, color = if (on) c.accent else c.muted, fontSize = 14.sp,
                                fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1,
                            )
                        }
                        Box(
                            Modifier.fillMaxWidth().height(3.dp)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(if (on) c.accent else Color.Transparent),
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f),
            beyondViewportPageCount = 1,
        ) { page ->
            when (page) {
                0 -> GstScreen(vm)
                1 -> CalcScreen(vm)
                2 -> BillScreen(vm)
                else -> HistoryScreen(vm)
            }
        }
    }
}
