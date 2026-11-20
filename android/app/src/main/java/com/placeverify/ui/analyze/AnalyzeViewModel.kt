package com.placeverify.ui.analyze

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placeverify.common.Resource
import com.placeverify.domain.models.Post
import com.placeverify.domain.repository.PostRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyzeUiState(
    val inputText: String = "",
    val sourceType: String = "paste",
    val isAnalyzing: Boolean = false,
    val isOcrScanning: Boolean = false,
    val resultPost: Post? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class AnalyzeViewModel @Inject constructor(
    private val postRepository: PostRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyzeUiState())
    val uiState: StateFlow<AnalyzeUiState> = _uiState.asStateFlow()

    fun onInputTextChanged(text: String) {
        _uiState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun onOcrStart() {
        _uiState.update { it.copy(isOcrScanning = true, errorMessage = null) }
    }

    fun onOcrCompleted(extractedText: String) {
        _uiState.update {
            it.copy(
                inputText = extractedText,
                sourceType = "screenshot",
                isOcrScanning = false,
                errorMessage = null
            )
        }
    }

    fun onOcrFailed(error: String) {
        _uiState.update {
            it.copy(
                isOcrScanning = false,
                errorMessage = "OCR Error: $error"
            )
        }
    }

    fun handleSharedText(sharedText: String) {
        _uiState.update {
            it.copy(
                inputText = sharedText,
                sourceType = "share",
                errorMessage = null
            )
        }
    }

    fun submitAnalysis() {
        val text = _uiState.value.inputText.trim()
        if (text.length < 10) {
            _uiState.update { it.copy(errorMessage = "Please enter or scan at least 10 characters.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }

            val res = postRepository.analyzePost(
                text = text,
                sourceType = _uiState.value.sourceType
            )

            when (res) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            resultPost = res.data,
                            errorMessage = null
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = res.message ?: "Analysis failed."
                        )
                    }
                }
                is Resource.Loading -> {
                    _uiState.update { it.copy(isAnalyzing = true) }
                }
            }
        }
    }

    fun reset() {
        _uiState.update { AnalyzeUiState() }
    }
}

