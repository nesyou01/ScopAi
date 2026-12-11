package dev.nesyou.scopai.data.core.utils

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import dev.nesyou.scopai.data.core.AppDispatchers
import kotlinx.coroutines.SupervisorJob
import me.tatarka.inject.annotations.Inject
import okio.FileSystem
import okio.Path.Companion.toOkioPath

@Inject
class DataStoreFactory(
    private val appContext: Context,
    private val appDispatchers: AppDispatchers,
) {
    fun <T> create(
        serializer: OkioSerializer<T>,
        fileName: String,
    ): DataStore<T> = DataStore.Builder(
        storage = OkioStorage(
            fileSystem = FileSystem.SYSTEM,
            serializer = serializer,
            producePath = { appContext.filesDir.resolve(fileName).toOkioPath() },
        ),
        context = appDispatchers.io + SupervisorJob(),
    ).build()
}
