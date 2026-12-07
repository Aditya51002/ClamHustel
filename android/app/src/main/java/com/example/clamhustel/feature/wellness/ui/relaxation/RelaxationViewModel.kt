package com.example.clamhustel.feature.wellness.ui.relaxation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class RelaxationViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _lastAwardedXp = MutableStateFlow<Int?>(null)
    val lastAwardedXp = _lastAwardedXp.asStateFlow()

    fun clearAwardedXp() {
        _lastAwardedXp.value = null
    }

    fun recordCompletion(
        type: String,
        pattern: String? = null,
        cyclesCompleted: Int = 0,
        durationSec: Int = 0,
        completed: Boolean,
        onResult: ((Int) -> Unit)? = null
    ) {
        if (!completed) {
            onResult?.invoke(0)
            return
        }
        viewModelScope.launch {
            val eventId = "$type-${UUID.randomUUID()}"
            when (
                val res = wellnessRepository.completeRelaxationExercise(
                    type = type,
                    pattern = pattern,
                    cyclesCompleted = cyclesCompleted,
                    durationSec = durationSec,
                    completed = true,
                    clientEventId = eventId
                )
            ) {
                is Result.Success -> {
                    _lastAwardedXp.value = res.data.xpAwarded
                    onResult?.invoke(res.data.xpAwarded)
                }
                is Result.Error -> {
                    onResult?.invoke(0)
                }
            }
        }
    }
}
