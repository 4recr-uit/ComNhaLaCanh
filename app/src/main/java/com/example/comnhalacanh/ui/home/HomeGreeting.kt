package com.example.comnhalacanh.ui.home

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.comnhalacanh.R
import com.example.comnhalacanh.ui.theme.BrandTerracotta
import com.example.comnhalacanh.ui.theme.SurfaceBeige
import com.example.comnhalacanh.ui.theme.TextCocoa
import com.example.comnhalacanh.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal enum class DayPart(
    @param:StringRes val greeting: Int,
    @param:StringRes val greetingNamed: Int,
    @param:ArrayRes val questions: Int,
) {
    Morning(R.string.home_greeting_morning, R.string.home_greeting_morning_named, R.array.home_questions_morning),
    Noon(R.string.home_greeting_noon, R.string.home_greeting_noon_named, R.array.home_questions_noon),
    Afternoon(R.string.home_greeting_afternoon, R.string.home_greeting_afternoon_named, R.array.home_questions_afternoon),
    Evening(R.string.home_greeting_evening, R.string.home_greeting_evening_named, R.array.home_questions_evening),
}

internal fun dayPartAt(time: LocalTime): DayPart = when (time.hour) {
    in 5..10 -> DayPart.Morning
    in 11..12 -> DayPart.Noon
    in 13..17 -> DayPart.Afternoon
    else -> DayPart.Evening
}

internal fun questionIndex(date: LocalDate, count: Int): Int =
    Math.floorMod(date.toEpochDay(), count.toLong()).toInt()

@Composable
internal fun HomeGreetingHeader(
    displayName: String?,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
    now: () -> LocalDateTime = LocalDateTime::now,
) {
    var current by remember { mutableStateOf(now()) }
    LifecycleResumeEffect(Unit) {
        current = now()
        onPauseOrDispose { }
    }

    val part = dayPartAt(current.toLocalTime())
    val name = displayName?.trim().orEmpty()
    val greeting = if (name.isNotEmpty()) {
        stringResource(part.greetingNamed, name)
    } else {
        stringResource(part.greeting)
    }
    val questions = stringArrayResource(part.questions)
    val question = questions[questionIndex(current.toLocalDate(), questions.size)]

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(onClick = onProfile, shape = CircleShape, color = SurfaceBeige, modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ic_person), stringResource(R.string.nav_profile), modifier = Modifier.padding(10.dp), tint = BrandTerracotta)
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleSmall,
                color = TextCocoa,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("home_greeting").semantics { heading() },
            )
            Text(
                text = question,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.testTag("home_question"),
            )
        }
    }
}
