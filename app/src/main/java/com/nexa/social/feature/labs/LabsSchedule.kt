package com.nexa.social.feature.labs

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal fun chooseLabsDate(
    context: Context,
    timestamp: Long,
    firstDay: LocalDate,
    onSelected: (LocalDate) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val selected = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        .coerceAtLeast(firstDay)
    DatePickerDialog(
        context,
        { _, year, month, day -> onSelected(LocalDate.of(year, month + 1, day)) },
        selected.year,
        selected.monthValue - 1,
        selected.dayOfMonth
    ).apply {
        datePicker.minDate = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
    }.show()
}

internal fun chooseLabsTime(context: Context, time: LocalTime, onSelected: (LocalTime) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onSelected(LocalTime.of(hour, minute)) },
        time.hour,
        time.minute,
        DateFormat.is24HourFormat(context)
    ).show()
}


@Composable
internal fun rememberLabsTime(intervalMillis: Long = 15_000): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(System.currentTimeMillis(), lifecycle, intervalMillis) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(intervalMillis)
            }
        }
    }
}
