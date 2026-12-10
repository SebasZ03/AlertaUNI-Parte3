package com.erns.alertauni.screen.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.SupabaseSimpleResponse
import com.erns.alertauni.data.remote.api.ApiConstants
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

sealed interface NotificationPostState {
    data object Loading : NotificationPostState
    data class Loaded(val post: PostEntity) : NotificationPostState
    data object Failed : NotificationPostState
}

@HiltViewModel
class NotificationPostDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val supabaseClient: Lazy<SupabaseClient>
) : ViewModel() {
    private val postId: String = savedStateHandle["postId"]
        ?: throw IllegalArgumentException("postId is required")
    private val mutableState = MutableStateFlow<NotificationPostState>(NotificationPostState.Loading)
    val state: StateFlow<NotificationPostState> = mutableState

    init {
        loadPost()
    }

    fun retry() {
        loadPost()
    }

    private fun loadPost() {
        viewModelScope.launch {
            mutableState.value = NotificationPostState.Loading
            try {
                val response = supabaseClient.get().functions.invoke(
                    ApiConstants.GET_POST_DETAIL,
                    buildJsonObject { put("post_id", postId) }
                )
                mutableState.value = NotificationPostState.Loaded(
                    response.body<SupabaseSimpleResponse<PostEntity>>().data
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.value = NotificationPostState.Failed
            }
        }
    }
}

@Composable
fun NotificationPostDetailScreen(
    onOpenComments: (Long) -> Unit,
    viewModel: NotificationPostDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    when (val current = state) {
        NotificationPostState.Loading -> Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
        }
        NotificationPostState.Failed -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No se pudo cargar este anuncio. Comprueba tu conexión y tus permisos.")
            TextButton(onClick = viewModel::retry) { Text("Reintentar") }
        }
        is NotificationPostState.Loaded -> Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(current.post.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                listOfNotNull(current.post.authorName, current.post.courseCode.takeIf(String::isNotBlank))
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelLarge
            )
            Text(current.post.content, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { onOpenComments(current.post.id) }) {
                Text("Ver comentarios")
            }
        }
    }
}
