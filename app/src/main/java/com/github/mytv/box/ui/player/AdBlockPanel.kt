package com.github.mytv.box.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.mytv.box.data.AdBlockMode
import com.github.mytv.box.data.AdBlockPrefs
import com.github.mytv.box.tvbox.adblock.Learning
import com.github.mytv.box.tvbox.adblock.RuleProposal
import com.github.mytv.box.ui.components.LoadingIndicator
import com.github.mytv.box.ui.vod.tvFocus

// ---------------------------------------------------------------------------------------------
// 去广告面板（docs/adblock-feasibility.md §6）：为什么还有广告（状态卡）、本次播放暂停、怎么去（自动跳过 / 彻底移除）、
// 标记广告、AI 找规律。认广告、删分片、归纳规则的算法在 :tvbox 的 adblock 包里，一次播放的状态在 [AdPlayback]，
// 这里的动作都由 PlayerScreen 来做。
// 入口在选集面板的「片头片尾」下面（[adBlockEntry]）；手机横屏够宽时功能行上也放一个按钮。
// ---------------------------------------------------------------------------------------------

/** 选集、线路面板里通向去广告面板的那一行。[summary] 是现状的一句话（「已认出 2 段广告」「没有能用的规则」）。 */
@Composable
fun adBlockEntry(summary: String?, onClick: () -> Unit) {
    ActionRow("去广告", summary, Icons.Rounded.Block, onClick)
}

/**
 * 去广告面板的内容。位置一律是原视频时间轴。
 * 标记广告分两步：广告开始时按「广告从这里开始」（[onMarkStart]），广告结束时按「到这里结束」（[onMarkEnd]）；
 * 中间关掉面板也不丢（[markStart] 存在播放页里）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.AdBlockContent(
    snapshot: AdSnapshot,
    prefs: AdBlockPrefs,
    /** 这部剧手动标过的广告段（原视频时间轴，`start until end`）；和片头片尾一样各集共用。 */
    marks: List<LongRange>,
    /** 标记能不能存下来（直链推送、临时地址没有剧名可记）。 */
    canMark: Boolean,
    onRemoveMark: (LongRange) -> Unit,
    markStart: Long?,
    onMarkStart: () -> Unit,
    onMarkEnd: () -> Unit,
    onMarkCancel: () -> Unit,
    /** 正在看这一集的列表（归纳规则、问模型）。 */
    busy: Boolean,
    /** 归纳出来、等着你拿主意的规则。 */
    learned: Learning.Learned?,
    onLearnedSave: () -> Unit,
    onLearnedDrop: () -> Unit,
    /** 上一步的结果说明（归纳不出来、模型没答上来、已经保存）。 */
    notice: String?,
    proposals: List<RuleProposal>,
    /** myHarness 里配好了模型服务。 */
    modelReady: Boolean,
    onAskModel: () -> Unit,
    onProposal: (RuleProposal, use: Boolean) -> Unit,
    onMode: (AdBlockMode) -> Unit,
    onPause: (Boolean) -> Unit,
    onConsent: (Boolean) -> Unit,
) {
    val ink = panelInk()
    val diagnosis = remember(snapshot) { AdDoctor.explain(snapshot) }
    val segmentCount = snapshot.report?.playlist?.segments?.size ?: 0

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = ink.row, contentColor = ink.fg) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(diagnosis.title, style = MaterialTheme.typography.titleSmall)
            Text(diagnosis.detail, style = MaterialTheme.typography.bodySmall, color = ink.dim)
        }
    }

    if (snapshot.applicable) {
        SwitchRow("本次播放暂停去广告", "这一集不去广告，下一集恢复", snapshot.paused, onPause)
    }

    SectionTitle("怎么去")
    ChoiceChips(AdBlockMode.entries, snapshot.mode, { it.label }, onMode)
    Text(
        "自动跳过：播到广告直接跳过去，提示条上可以撤销。彻底移除：把广告分片从列表里删掉，广告完全不出现；" +
            "列表里有改不了的结构时，这一集退回自动跳过。" + if (snapshot.enabled) "" else "（去广告关着，现在选哪种都不生效。）",
        style = MaterialTheme.typography.bodySmall, color = ink.dim,
    )

    if (snapshot.applicable) {
        SectionTitle("标记广告")
        Text(
            "看到广告时：广告开始按「广告从这里开始」，广告结束按「到这里结束」。myBox 会从这一集的列表里归纳一条规则，以后同一类片子自动去掉。" +
                if (canMark) "归纳不出来也没关系：标下的这一段和片头片尾一样按这部剧记，各集播到这一段都会跳过。" else "这个地址记不住位置，只能靠归纳出来的规则。",
            style = MaterialTheme.typography.bodySmall, color = ink.dim,
        )
        if (markStart == null) {
            TextButtonChip("广告从这里开始", onMarkStart)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("从 ${formatTime(markStart)} 开始", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("广告播完时按「到这里结束」", style = MaterialTheme.typography.bodySmall, color = ink.dim)
                }
                TextButtonChip("到这里结束", onMarkEnd)
                IconButton(onMarkCancel, modifier = Modifier.tvFocus(CircleShape)) { Icon(Icons.Rounded.Close, "取消标记", tint = ink.fg) }
            }
        }
        marks.forEach { range ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "这部剧各集 ${formatTime(range.first)}–${formatTime(range.last + 1)}", Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = ink.dim,
                )
                IconButton({ onRemoveMark(range) }, modifier = Modifier.tvFocus(CircleShape)) { Icon(Icons.Rounded.Delete, "删除这段标记", tint = ink.fg) }
            }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LoadingIndicator(Modifier.size(16.dp), color = ink.fg)
                Text("  正在看这一集的列表…", style = MaterialTheme.typography.bodySmall, color = ink.dim)
            }
        }
        notice?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ink.dim) }
        learned?.let { l ->
            RuleCard(
                title = l.rule.name.ifBlank { "归纳出一条规则" },
                condition = l.rule.match.describe(),
                effect = "在这一集里会去掉：${AdRuleAi.blocksText(l.hits, segmentCount)}",
                primary = "保存，以后都这样", secondary = "不存规则", onPrimary = onLearnedSave, onSecondary = onLearnedDrop,
            )
        }
    }

    SectionTitle("AI 找规律")
    SwitchRow(
        "允许问模型",
        "把这一集列表的结构（主机、每片时长和位置，不含播放地址）交给你在 myHarness 里配置的模型，要回几条候选规则。点一次问一次，规则要你点「启用」才生效。",
        prefs.ai, onConsent,
    )
    if (prefs.ai) {
        when {
            !modelReady -> Text("还没有配置模型服务，先在 myHarness 里添加一个。", style = MaterialTheme.typography.bodySmall, color = ink.dim)
            snapshot.applicable -> TextButtonChip(if (busy) "正在问模型…" else "让模型找规律", onAskModel)
        }
        proposals.forEach { p ->
            RuleCard(
                title = p.rule.name.ifBlank { "模型给的规则" },
                condition = p.rule.match.describe(),
                effect = "在这一集里会去掉：${AdRuleAi.blocksText(p.blocks, segmentCount)}",
                primary = "启用", secondary = "忽略", onPrimary = { onProposal(p, true) }, onSecondary = { onProposal(p, false) },
            )
        }
    }

    SectionTitle("规则")
    Text(
        "学出来的规则 ${prefs.rules.size} 条，启用 ${prefs.rules.count { it.enabled }} 条。配置里自带的 m3u8 去广规则不用学，自动生效。" +
            "每条规则的开关、删除和命中情况在 设置 › 去广告。",
        style = MaterialTheme.typography.bodySmall, color = ink.dim,
    )
}

/** 一条候选规则：名字、条件、在这一集里会去掉哪几处，下面是两个选择（电视遥控器上只要「启用」「忽略」）。 */
@Composable
private fun RuleCard(title: String, condition: String, effect: String, primary: String, secondary: String, onPrimary: () -> Unit, onSecondary: () -> Unit) {
    val ink = panelInk()
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = ink.row, contentColor = ink.fg) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(condition, style = MaterialTheme.typography.bodySmall, color = ink.dim)
            Text(effect, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(2.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButtonChip(primary, onPrimary)
                TextButtonChip(secondary, onSecondary)
            }
        }
    }
}
