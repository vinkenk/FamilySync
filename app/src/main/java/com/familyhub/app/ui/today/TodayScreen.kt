package com.familyhub.app.ui.today

import com.familyhub.app.ui.look.ThemePickerDialog
import com.familyhub.app.ui.voice.SayItButton
import com.familyhub.app.ui.voice.rememberVoiceAdd
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.ListItem
import com.familyhub.app.data.ListWithItems
import com.familyhub.app.data.Member
import com.familyhub.app.data.Message
import com.familyhub.app.data.Reward
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.ui.shared.SharedPlanCard
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.GradientBanner
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.MemberAvatar
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.StarPill
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.ui.components.cheer
import com.familyhub.app.ui.theme.AvatarColors
import com.familyhub.app.ui.theme.FunGradients
import com.familyhub.app.ui.theme.StarGold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import java.time.temporal.WeekFields
import androidx.compose.ui.text.font.FontStyle

class TodayViewModel(private val familyId: String) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val listsRepo = ServiceLocator.listsRepository
    private val familyRepo = ServiceLocator.familyRepository

    /** Events from today through the next 7 days. */
    val upcoming: StateFlow<List<FamilyEvent>> = ServiceLocator.calendarRepository
        .observeEvents(
            familyId,
            LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli(),
            LocalDate.now().plusDays(8).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lists: StateFlow<List<ListWithItems>> = listsRepo.observeAllLists(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val latestMessages: StateFlow<List<Message>> = ServiceLocator.chatRepository.observeMessages(familyId, limit = 3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<Member>> = familyRepo.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shared: StateFlow<List<SharedEvent>> = ServiceLocator.sharedEventsRepository.observeForFamily(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rewards: StateFlow<List<Reward>> = familyRepo.observeRewards(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun complete(listId: String, item: ListItem, me: UserProfile) {
        viewModelScope.launch { runCatching { listsRepo.setDone(familyId, listId, item, true, me) } }
    }

    suspend fun redeem(me: UserProfile, reward: Reward): Boolean =
        runCatching { familyRepo.redeem(familyId, me, reward) }.getOrDefault(false)
}

private fun greeting(): Pair<String, String> = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning" to "🌞"
    in 12..17 -> "Good afternoon" to "🌈"
    else -> "Good evening" to "🌙"
}

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
}

@Composable
fun TodayScreen(
    profile: UserProfile,
    familyId: String,
    familyName: String,
    onOpenCalendar: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenList: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenShared: (String) -> Unit,
    onOpenSharedPlans: () -> Unit,
) {
    val vm: TodayViewModel = viewModel { TodayViewModel(familyId) }
    val upcoming by vm.upcoming.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val messages by vm.latestMessages.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val rewards by vm.rewards.collectAsStateWithLifecycle()
    val shared by vm.shared.collectAsStateWithLifecycle()
    val upcomingShared = shared.filter { it.endMillis + 86_400_000L >= System.currentTimeMillis() }.take(3)
    val celebrate = LocalCelebrate.current
    val scope = rememberCoroutineScope()
    var confirmReward by remember { mutableStateOf<Reward?>(null) }

    val me = members.firstOrNull { it.uid == profile.uid }
    val myStars = me?.stars ?: 0
    val myJobs = lists.flatMap { lw -> lw.items.filter { it.assigneeId == profile.uid && !it.done }.map { lw to it } }
    val myJobsTotal = lists.sumOf { lw -> lw.items.count { it.assigneeId == profile.uid } }
    val (hello, sky) = greeting()
    val voice = rememberVoiceAdd(profile, familyId, familyName)

    var pickingTheme by remember { mutableStateOf(false) }
    if (pickingTheme) ThemePickerDialog(profile, onDismiss = { pickingTheme = false })

    ScreenScaffold(
        title = familyName,
        actions = { TextButton(onClick = { pickingTheme = true }) { Text("🎨", fontSize = 22.sp) } },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 👋 Hello banner with my stars
            item {
                GradientBanner(brush = FunGradients[0], emoji = me?.emoji?.ifEmpty { null } ?: sky) {
                    Column {
                        Text("Hi, ${profile.name.substringBefore(' ')}! 👋", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            "$hello · " + LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        DailyGoal(done = myJobsTotal - myJobs.size, total = myJobsTotal, modifier = Modifier.padding(top = 12.dp))
                        StarPill(myStars, big = true, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }

            // 📅 This week at a glance; dots mark busy days
            item { WeekStrip(upcoming, onOpenCalendar) }

            // 🎤 Say what's coming up instead of typing it
            item { SayItButton(voice) }

            // 💪 My jobs: big, tappable, and they earn stars
            item { SectionHeader("💪", "My jobs", if (myJobs.isEmpty()) null else "${myJobs.size} to do") }
            if (myJobs.isEmpty()) {
                item {
                    FunEmptyCard("🏖️", "No jobs for you right now. Enjoy!")
                }
            } else {
                items(myJobs, key = { (_, item) -> item.id }) { (lw, item) ->
                    JobCard(
                        emoji = lw.list.displayEmoji,
                        text = item.text,
                        listName = lw.list.name,
                        stars = item.stars,
                        colorIndex = item.text.length,
                        onDone = {
                            vm.complete(lw.list.id, item, profile)
                            celebrate("+${item.stars} ⭐ ${cheer()}")
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            // 🏆 Star chart
            if (members.isNotEmpty()) {
                item { SectionHeader("🏆", "Star chart", null) }
                item { StarChart(members, profile.uid) }
            }

            // 🎁 Rewards
            if (rewards.isNotEmpty()) {
                item { SectionHeader("🎁", "Rewards", "You have ⭐ $myStars") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(rewards, key = { it.id }) { reward ->
                            RewardCard(reward, myStars, onClick = { confirmReward = reward })
                        }
                    }
                }
            }

            // 🤝 Plans with other families
            item { SectionHeader("🤝", "Shared plans", null, onMore = onOpenSharedPlans) }
            if (upcomingShared.isEmpty()) {
                item { FunEmptyCard("🏖️", "Plan a staycation or party with another family!") }
            } else {
                items(upcomingShared, key = { "shared-" + it.id }) { plan ->
                    SharedPlanCard(plan, familyId, onClick = { onOpenShared(plan.id) })
                }
            }

            // 📅 Coming up
            item { SectionHeader("📅", "Coming up", null, onMore = onOpenCalendar) }
            if (upcoming.isEmpty()) {
                item { FunEmptyCard("🌤️", "Nothing planned this week.") }
            } else {
                items(upcoming.take(5), key = { it.id }) { event -> EventRow(event, members, onOpenCalendar) }
            }

            // 📝 Lists
            if (lists.isNotEmpty()) {
                item { SectionHeader("📝", "Lists", null, onMore = onOpenLists) }
                items(lists, key = { "list-" + it.list.id }) { lw -> ListProgressRow(lw, onClick = { onOpenList(lw.list.id) }) }
            }

            // 💬 Latest messages
            item { SectionHeader("💬", "Chat", null, onMore = onOpenChat) }
            item {
                Card(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (messages.isEmpty()) Text("Say hi to your family! 👋")
                        messages.forEach { m ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MemberAvatar(members, m.senderId, m.senderName, size = 32.dp)
                                Text(
                                    "${m.senderName.substringBefore(' ')}: ${m.text}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    confirmReward?.let { reward ->
        val canAfford = myStars >= reward.cost
        AlertDialog(
            onDismissRequest = { confirmReward = null },
            icon = { Text(reward.emoji, fontSize = 48.sp) },
            title = { Text(reward.title, textAlign = TextAlign.Center) },
            text = {
                Text(
                    if (canAfford) "Swap ${reward.cost} ⭐ for this? You'll have ${myStars - reward.cost} ⭐ left."
                    else "You need ${reward.cost - myStars} more ⭐. Keep going, you can do it! 💪",
                    textAlign = TextAlign.Center,
                )
            },
            confirmButton = {
                if (canAfford) {
                    TextButton(onClick = {
                        confirmReward = null
                        scope.launch {
                            if (vm.redeem(profile, reward)) celebrate("${reward.emoji} Enjoy your ${reward.title}!")
                        }
                    }) { Text("Yes, swap!") }
                } else {
                    TextButton(onClick = { confirmReward = null }) { Text("OK") }
                }
            },
            dismissButton = if (canAfford) { { TextButton(onClick = { confirmReward = null }) { Text("Not now") } } } else null,
        )
    }
}

/** "Daily goal": how many of my jobs are done, on a frosted panel inside the hello banner. */
@Composable
private fun DailyGoal(done: Int, total: Int, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, label = "goal")
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.2f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("My jobs", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
        if (total == 0) {
            Text("Nothing to do. Enjoy your day! 🏖️", style = MaterialTheme.typography.titleMedium, color = Color.White)
        } else {
            Text(
                if (done == total) "All $total done! 🎉" else "$done / $total done",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(Color.White))
            }
        }
        Text(
            "“${dailyQuote(LocalDate.now())}”",
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}

/** Mon–Sun with today highlighted and a dot under each day that has something on. */
@Composable
private fun WeekStrip(events: List<FamilyEvent>, onClick: () -> Unit) {
    val today = LocalDate.now()
    val days = remember(today) { weekOf(today, WeekFields.of(Locale.getDefault()).firstDayOfWeek) }
    val busy = remember(events) { busyDays(events, ZoneId.systemDefault()) }
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp)) {
            days.forEach { day ->
                val isToday = day == today
                val past = day.isBefore(today)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isToday) colors.primary else Color.Transparent)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val text = when {
                        isToday -> colors.onPrimary
                        past -> colors.onSurfaceVariant.copy(alpha = 0.5f)
                        else -> colors.onSurface
                    }
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = text,
                    )
                    Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = text)
                    Box(
                        Modifier
                            .padding(top = 2.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    day !in busy -> Color.Transparent
                                    isToday -> colors.onPrimary
                                    else -> colors.secondary
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(emoji: String, title: String, note: String?, onMore: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 24.sp)
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp).weight(1f))
        if (note != null) Text(note, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onMore != null) TextButton(onClick = onMore) { Text("See all") }
    }
}

@Composable
private fun FunEmptyCard(emoji: String, text: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 36.sp)
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
        }
    }
}

/** A big colourful job card with a round "done" button. */
@Composable
private fun JobCard(
    emoji: String,
    text: String,
    listName: String,
    stars: Int,
    colorIndex: Int,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = AvatarColors[Math.floorMod(colorIndex, AvatarColors.size)]
    val press = remember { MutableInteractionSource() }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.18f)),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(color.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 30.sp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(text, style = MaterialTheme.typography.titleMedium)
                Text("$listName · earns ${"⭐".repeat(stars.coerceIn(1, 5))}", style = MaterialTheme.typography.bodySmall)
            }
            Box(
                Modifier
                    .bouncy(press)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(color)
                    .clickable(interactionSource = press, indication = null, onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Everyone's stars as growing bars; the leader wears a crown. */
@Composable
private fun StarChart(members: List<Member>, myUid: String) {
    val max = (members.maxOfOrNull { it.stars } ?: 0).coerceAtLeast(1)
    val leader = members.maxByOrNull { it.stars }?.takeIf { it.stars > 0 }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            members.sortedByDescending { it.stars }.forEach { m ->
                val fraction by animateFloatAsState(m.stars.toFloat() / max, label = "stars")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Avatar(m.name, m.colorIndex, size = 40.dp, emoji = m.emoji)
                        if (m.uid == leader?.uid) Text("👑", fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            m.name.substringBefore(' ') + if (m.uid == myUid) " (you)" else "",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(AvatarColors[Math.floorMod(m.colorIndex, AvatarColors.size)]),
                            )
                        }
                    }
                    Text("⭐ ${m.stars}", fontWeight = FontWeight.Bold, color = StarGold)
                }
            }
        }
    }
}

@Composable
private fun RewardCard(reward: Reward, myStars: Int, onClick: () -> Unit) {
    val progress = (myStars.toFloat() / reward.cost.coerceAtLeast(1)).coerceIn(0f, 1f)
    val press = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = press,
        modifier = Modifier.width(140.dp).bouncy(press),
        colors = CardDefaults.cardColors(
            containerColor = if (progress >= 1f) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(reward.emoji, fontSize = 40.sp)
            Text(reward.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, textAlign = TextAlign.Center)
            Text("⭐ ${reward.cost}", fontWeight = FontWeight.Bold, color = StarGold)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
            )
            if (progress >= 1f) Text("You can get it! 🎉", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun EventRow(event: FamilyEvent, members: List<Member>, onClick: () -> Unit) {
    val start = Instant.ofEpochMilli(event.startMillis).atZone(ZoneId.systemDefault())
    val time = if (event.allDay) "All day" else start.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(event.emoji, fontSize = 32.sp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium)
                Text("${dayLabel(start.toLocalDate())} · $time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MemberAvatar(members, event.createdBy, event.createdByName, size = 32.dp)
        }
    }
}

@Composable
private fun ListProgressRow(lw: ListWithItems, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(lw.list.displayEmoji, fontSize = 28.sp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(lw.list.name, style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(
                    progress = { lw.progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(if (lw.items.isNotEmpty() && lw.doneCount == lw.items.size) "🎉" else "${lw.doneCount}/${lw.items.size}")
        }
    }
}
