package com.nexa.social.feature.pulse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsKabaddi
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import com.nexa.social.ui.components.NexaTopBar

internal enum class PulseCityTab(
    val label: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    TODAY("اليوم", "نبض نيكسا", "كل يوم تجربة جديدة", Icons.Rounded.Bolt),
    COMPETE("نافس", "نافس", "اختر ساحتك • نتائج وقواعد واضحة", Icons.Rounded.EmojiEvents),
    DISCOVER("اكتشف", "اكتشف", "الأنشطة والمواهب والفعاليات", Icons.Rounded.Explore),
    SHOP("المتجر", "متجر النبض", "عملات تجميلية • لا قيمة نقدية", Icons.Rounded.Storefront),
    IDENTITY("هويتي", "هويتي", "بصمة النبض • رتب وإنجازات", Icons.Rounded.Person)
}

private data class Destination(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private data class CityPage(
    val eyebrow: String,
    val title: String,
    val description: String,
    val cta: String,
    val target: String,
    val tiles: List<Destination>,
    val rows: List<Destination>
)

private fun dest(key: String, title: String, sub: String, icon: ImageVector) =
    Destination(key, title, sub, icon)

private fun page(tab: PulseCityTab): CityPage = when (tab) {
    PulseCityTab.TODAY -> CityPage(
        eyebrow = "تحدي اليوم",
        title = "اصنع نبضتك الخاصة",
        description = "شارك واكتشف تجارب المجتمع.",
        cta = "شارك في تحدي اليوم",
        target = "daily",
        tiles = listOf(
            dest("tab:COMPETE", "المنافسات", "بطولات ومواجهات", Icons.Rounded.EmojiEvents),
            dest("tab:DISCOVER", "الاكتشاف", "رادار وفعاليات", Icons.Rounded.Radar),
            dest("community", "المجتمع", "مواهب وتعاون", Icons.Rounded.Groups),
            dest("tab:SHOP", "المكافآت", "محفظة وهدايا", Icons.Rounded.AccountBalanceWallet)
        ),
        rows = listOf(
            dest("calendar", "تقويم النبض", "المنافسات الحالية والقادمة", Icons.Rounded.CalendarMonth),
            dest("notifications", "إشعارات النبض", "الدعوات والنتائج والتنبيهات", Icons.Rounded.Notifications),
            dest("archive", "أرشيف التحديات", "تصفح التحديات السابقة", Icons.Rounded.History),
            dest("daily", "المشاركات", "نبضات المجتمع ومناقشاته", Icons.Rounded.Forum)
        )
    )
    PulseCityTab.COMPETE -> CityPage(
        eyebrow = "ساحة المنافسات",
        title = "تحديات نيكسا",
        description = "اكتشف التحديات النشطة والقادمة ونتائجك.",
        cta = "استعرض كل التحديات",
        target = "challenges",
        tiles = listOf(
            dest("duel", "ساحة المواجهات", "منافسة فردية", Icons.Rounded.SportsKabaddi),
            dest("world_league", "دوري العوالم", "جدول وترتيب", Icons.Rounded.Public),
            dest("lightning", "تحديات البرق", "5 • 15 • 30 دقيقة", Icons.Rounded.Bolt),
            dest("quiz", "معركة العقول", "أسئلة وترتيب", Icons.Rounded.Psychology)
        ),
        rows = listOf(
            dest("my_challenges", "تحدياتي", "انضماماتك ومشاركاتك وتصويتك", Icons.Rounded.Person),
            dest("cup", "كأس نيكسا", "التصفيات والجولات", Icons.Rounded.EmojiEvents),
            dest("kingdoms", "ممالك النبض", "فرق دائمة وأعضاء", Icons.Rounded.Shield),
            dest("team", "تحديات الفرق", "انضم إلى فريق", Icons.Rounded.Groups),
            dest("private", "التحديات الخاصة", "دعوة الأصدقاء", Icons.Rounded.Lock),
            dest("live", "النبض المباشر", "فعاليات وتصويت متجدد", Icons.Rounded.LiveTv),
            dest("season", "البطولات الموسمية", "أسبوعية وشهرية", Icons.Rounded.MilitaryTech),
            dest("world", "بطولات العوالم", "نافس باسم عالمك", Icons.Rounded.Public),
            dest("board", "لوحة المتصدرين", "يومي • أسبوعي • شهري", Icons.Rounded.Leaderboard),
            dest("votes", "التصويت المباشر", "صوت لمشاركة", Icons.Rounded.HowToVote),
            dest("cup_bracket", "شجرة الكأس", "المباريات والمتأهلون", Icons.Rounded.AccountTree),
            dest("create", "إنشاء تحدٍّ", "أنشئ منافستك", Icons.Rounded.AddCircleOutline)
        )
    )
    PulseCityTab.DISCOVER -> CityPage(
        eyebrow = "رادار النبض",
        title = "الفعاليات الآن",
        description = "اكتشف الأنشطة دون كشف موقعك.",
        cta = "فتح الرادار",
        target = "radar",
        tiles = listOf(
            dest("map", "نبض العالم", "النشاط المجمع", Icons.Rounded.Public),
            dest("calendar", "تقويم النبض", "الفعاليات والمنافسات", Icons.Rounded.CalendarMonth),
            dest("academy", "أكاديمية النبض", "مسارات التعلم", Icons.Rounded.School),
            dest("talent", "نبض المواهب", "اكتشف الإبداع", Icons.Rounded.AutoAwesome)
        ),
        rows = listOf(
            dest("media", "النبض الصوتي والمرئي", "مسابقات تدعم الصوت والصورة والفيديو", Icons.Rounded.GraphicEq),
            dest("polls", "نبض الرأي", "استطلاعات المجتمع", Icons.Rounded.Poll),
            dest("projects", "نبض التعاون", "مشاريع وقصص مشتركة", Icons.Rounded.Workspaces),
            dest("community", "مجتمع النبض", "كل أنواع التحديات", Icons.Rounded.Groups),
            dest("anon", "النبض المجهول", "شارك دون إظهار اسمك", Icons.Rounded.VisibilityOff)
        )
    )
    PulseCityTab.SHOP -> CityPage(
        eyebrow = "محفظتي",
        title = "رصيد عملات نيكسا",
        description = "العملات تُكتسب من مكافآت الإنجازات.",
        cta = "عرض المحفظة",
        target = "wallet",
        tiles = listOf(
            dest("shop:frame", "إطارات شخصية", "أورورا • ذهبي", Icons.Rounded.FilterFrames),
            dest("shop:theme", "ثيمات", "المحيط • الوردي", Icons.Rounded.Palette),
            dest("shop:badge", "أوسمة", "نجمة النبض", Icons.Rounded.MilitaryTech),
            dest("gifts", "هدايا", "تقدير الأصدقاء", Icons.Rounded.CardGiftcard)
        ),
        rows = listOf(
            dest("rewards", "المكافآت", "استلم المكافآت المؤهلة", Icons.Rounded.EmojiEvents),
            dest("inventory", "مشترياتي", "جهّز المظاهر المملوكة", Icons.Rounded.Inventory2),
            dest("wallet", "سجل العمليات", "الخصومات والإهداءات", Icons.Rounded.AccountBalanceWallet)
        )
    )
    PulseCityTab.IDENTITY -> CityPage(
        eyebrow = "بصمة النبض",
        title = "رحلتك في نيكسا",
        description = "الرتبة والخبرة والمظهر الشخصي.",
        cta = "عرض جواز النبض",
        target = "passport",
        tiles = listOf(
            dest("museum", "متحف الإنجازات", "كؤوس وأوسمة", Icons.Rounded.EmojiEvents),
            dest("passport", "جواز السفر", "مشاركات وفعاليات", Icons.Rounded.Badge),
            dest("missions", "المهام", "تقدم اختياري", Icons.Rounded.Checklist),
            dest("inventory", "التخصيص", "مظهر وإطار", Icons.Rounded.Palette)
        ),
        rows = listOf(
            dest("identity", "بصمة النبض", "الرتبة والمظهر المجهز", Icons.Rounded.Person),
            dest("xp", "نقاط الخبرة", "مستويات وتقدم", Icons.Rounded.TrendingUp),
            dest("streak", "سلسلة النبض", "أيام المشاركة المتتالية", Icons.Rounded.LocalFireDepartment),
            dest("hall", "قاعة المشاهير", "ترتيب المبدعين", Icons.Rounded.MilitaryTech),
            dest("justice", "مركز العدالة", "اعتراضات ومراجعة النتائج", Icons.Rounded.Gavel),
            dest("notifications", "الإشعارات", "الدعوات والنتائج", Icons.Rounded.Notifications)
        )
    )
}

@Composable
internal fun PulseCityNav(
    tab: PulseCityTab,
    todayBadge: Int = 0,
    identityBadge: Int = 0,
    onTab: (PulseCityTab) -> Unit
) {
    val colors = pulseColors()
    Surface(
        color = colors.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PulseCityTab.entries.forEach { item ->
                val selected = tab == item
                val badgeCount = when (item) {
                    PulseCityTab.TODAY -> todayBadge
                    PulseCityTab.IDENTITY -> identityBadge
                    else -> 0
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                            else Color.Transparent
                        )
                        .clickable(role = Role.Tab) { onTab(item) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    BadgedBox(
                        badge = {
                            if (badgeCount > 0) {
                                Badge(containerColor = colors.pink, contentColor = Color.White) {
                                    Text(if (badgeCount > 9) "9+" else badgeCount.toString(), fontSize = 9.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) colors.primary else colors.onSurfaceMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.primary else colors.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun PulseCityDashboard(
    tab: PulseCityTab,
    promptTitle: String?,
    promptDescription: String?,
    onOpen: (String) -> Unit,
    owner: Boolean = false,
    todayEntriesCount: Int = 0,
    incomingInvitesCount: Int = 0,
    unreadNoticesCount: Int = 0
) {
    val colors = pulseColors()
    val p = page(tab)
    val accent = when (tab) {
        PulseCityTab.TODAY -> colors.gold
        PulseCityTab.COMPETE -> colors.gold
        PulseCityTab.DISCOVER -> colors.secondary
        PulseCityTab.SHOP -> colors.gold
        PulseCityTab.IDENTITY -> colors.primary
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "dash_hero") {
            PulseHeroCard(accent = accent) {
                Text(
                    text = p.eyebrow,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (tab == PulseCityTab.TODAY) promptTitle ?: p.title else p.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (tab == PulseCityTab.TODAY) {
                        promptDescription?.takeIf { it.isNotBlank() } ?: p.description
                    } else p.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceMuted,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                if (tab == PulseCityTab.TODAY && (todayEntriesCount > 0 || incomingInvitesCount > 0)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (todayEntriesCount > 0) {
                            PulseStatusPill("$todayEntriesCount مشاركة اليوم", colors.primary, Icons.Rounded.Forum)
                        }
                        if (incomingInvitesCount > 0) {
                            PulseStatusPill("$incomingInvitesCount دعوة تحدٍ", colors.gold, Icons.Rounded.SportsKabaddi)
                        }
                    }
                }
                PulsePrimaryButton(
                    onClick = { onOpen(p.target) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(p.cta, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (tab == PulseCityTab.TODAY) {
            item(key = "today_quick_pair") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PulseCompactTile(
                        icon = Icons.Rounded.TrendingUp,
                        label = "نقاط الخبرة",
                        accent = colors.primary,
                        modifier = Modifier.weight(1f)
                    ) { onOpen("xp") }
                    PulseCompactTile(
                        icon = Icons.Rounded.Checklist,
                        label = "المهام",
                        accent = colors.gold,
                        modifier = Modifier.weight(1f)
                    ) { onOpen("missions") }
                    PulseCompactTile(
                        icon = Icons.Rounded.SportsKabaddi,
                        label = "المواجهات",
                        accent = colors.pink,
                        modifier = Modifier.weight(1f)
                    ) { onOpen("duel") }
                }
            }
            item(key = "today_section_header") {
                Text(
                    text = "استكشف نبض نيكسا",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        p.tiles.chunked(2).forEachIndexed { rowIdx, pair ->
            item(key = "tile_row_${tab.name}_$rowIdx") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        PulseCompactTile(
                            icon = item.icon,
                            label = item.title,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        ) { onOpen(item.key) }
                    }
                }
            }
        }

        p.rows.forEach { row ->
            item(key = "row_${tab.name}_${row.key}") {
                val rowBadge = when (row.key) {
                    "notifications" -> unreadNoticesCount
                    "daily" -> incomingInvitesCount
                    else -> 0
                }
                PulseNavRow(
                    icon = row.icon,
                    title = row.title,
                    subtitle = row.subtitle,
                    accent = accent,
                    badgeCount = rowBadge
                ) { onOpen(row.key) }
            }
        }

        if (owner && tab == PulseCityTab.IDENTITY) {
            item(key = "owner_admin_row") {
                PulseNavRow(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "إدارة نبض نيكسا",
                    subtitle = "لوحة المالك • البلاغات والتحكم",
                    accent = colors.gold
                ) { onOpen("pulse_admin") }
            }
        }

        item(key = "dash_footer") { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
internal fun PulseCityCommunity(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    media: Boolean = false
) {
    val colors = pulseColors()
    val sections = if (media) {
        listOf(
            dest("creative", "الإبداع المرئي", "صور وفيديو", Icons.Rounded.Palette),
            dest("talent", "المواهب", "صور وفيديو وصوت", Icons.Rounded.AutoAwesome),
            dest("custom", "تحديات المجتمع", "مشاركات صوتية ومرئية", Icons.Rounded.GraphicEq)
        )
    } else {
        listOf(
            dest("custom", "تحديات المجتمع", "أنشئ تحديًا أو شارك", Icons.Rounded.Groups),
            dest("talent", "نبض المواهب", "اكتشف أعمال المجتمع", Icons.Rounded.AutoAwesome),
            dest("creative", "الإبداع", "الفنون والتصميم", Icons.Rounded.Palette),
            dest("charity", "نبض الخير", "مبادرات آمنة", Icons.Rounded.VolunteerActivism),
            dest("projects", "التعاون", "مشاريع وقصص مشتركة", Icons.Rounded.Workspaces),
            dest("country", "الثقافات", "تجارب متنوعة", Icons.Rounded.Public),
            dest("opinion", "الرأي", "تحديات الرأي", Icons.Rounded.Forum),
            dest("polls", "الاستطلاعات", "أنشئ تصويتًا", Icons.Rounded.Poll),
            dest("anon", "النبض المجهول", "مشاركات دون اسم", Icons.Rounded.TheaterComedy),
            dest("media", "الصوت والصورة", "مشاركات متعددة الوسائط", Icons.Rounded.GraphicEq)
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        NexaTopBar(title = if (media) "النبض الصوتي والمرئي" else "مجتمع النبض", onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            sections.forEach { item ->
                item(key = "comm_${item.key}") {
                    PulseNavRow(
                        icon = item.icon,
                        title = item.title,
                        subtitle = item.subtitle,
                        accent = colors.primary
                    ) { onOpen(item.key) }
                }
            }
        }
    }
}
