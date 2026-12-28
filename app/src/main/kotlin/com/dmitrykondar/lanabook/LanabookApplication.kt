package com.dmitrykondar.lanabook

import android.app.Application
import com.dmitrykondar.lanabook.data.TaskRepository
import com.dmitrykondar.lanabook.di.ApplicationScope
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class LanabookApplication : Application() {
  @Inject lateinit var tasks: TaskRepository

  @Inject @ApplicationScope lateinit var scope: CoroutineScope

  override fun onCreate() {
    super.onCreate()
    // A delete whose Undo window was cut short by the app closing becomes final now.
    scope.launch { tasks.purgeDeleted() }
  }
}
