package dev.nesyou.scopai

import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nesyou.scopai.domain.aimodels.model.AiModel
import dev.nesyou.scopai.domain.aimodels.repository.ModelRepository
import dev.nesyou.scopai.domain.model.ImmutableList
import dev.nesyou.scopai.ui.chat.ChatPresenter
import dev.nesyou.scopai.ui.chat.ChatState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatPresenterTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun modelsAreNullUntilTheCatalogEmitsAnEmptyList() {
        val request = CompletableDeferred<ImmutableList<AiModel>>()
        val repository = object : ModelRepository {
            override fun getModels(): Flow<ImmutableList<AiModel>> = flow { emit(request.await()) }
        }
        val presenter = ChatPresenter(repository)
        var latest: ChatState? = null
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val state = presenter.present()
                SideEffect { latest = state }
            }
        }
        compose.runOnIdle {
            assertNotNull(latest)
            assertNull(latest!!.models)
        }

        request.complete(ImmutableList())
        compose.waitUntil(5_000) { latest?.models != null }
        compose.runOnIdle {
            assertTrue(latest!!.models!!.isEmpty())
        }
    }
}
