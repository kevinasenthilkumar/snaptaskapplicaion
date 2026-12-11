package com.example.snaptask.di

import android.content.Context
import com.example.snaptask.data.ai.LocalClassifier
import com.example.snaptask.data.ai.LocalOcrProcessor
import com.example.snaptask.data.ai.assistant.ModelDownloadManager
import com.example.snaptask.data.ai.assistant.MultimodalEmbedder
import com.example.snaptask.data.ai.assistant.PhotoIndexManager
import com.example.snaptask.data.cleaner.MediaCleaner
import com.example.snaptask.data.local.AppDatabase
import com.example.snaptask.data.local.PreferencesManager
import com.example.snaptask.data.local.SafFolderManager
import com.example.snaptask.data.local.ai.AssistantIndexDatabase
import com.example.snaptask.data.network.AuthInterceptor
import com.example.snaptask.data.network.RetrofitClient
import com.example.snaptask.data.repository.*

/**
 * Manual DI container — instantiated once in SnapTaskApplication.
 * Screenshot scanning, OCR, and AI classification operate strictly offline via SAF
 * with zero network dependency or screenshot data leaving the device.
 */
class AppContainer(context: Context) {

    init {
        LocalClassifier.ensureInitialized(context)
    }

    val database = AppDatabase.getDatabase(context)
    val assistantIndexDatabase = AssistantIndexDatabase.getInstance(context)
    val preferencesManager = PreferencesManager(context)
    val safFolderManager = SafFolderManager(context)
    val ocrProcessor = LocalOcrProcessor(context)
    val modelDownloadManager = ModelDownloadManager(context)
    val multimodalEmbedder = MultimodalEmbedder(context, modelDownloadManager)
    val photoIndexManager = PhotoIndexManager(
        context = context,
        safFolderManager = safFolderManager,
        ocrProcessor = ocrProcessor,
        multimodalEmbedder = multimodalEmbedder,
        indexDatabase = assistantIndexDatabase,
    )

    private val authInterceptor = AuthInterceptor(preferencesManager)
    private val apiService = RetrofitClient.create(authInterceptor)

    val authRepository = AuthRepository(apiService, preferencesManager, database, safFolderManager)
    val screenshotRepository = ScreenshotRepository(context, safFolderManager, database)
    val mediaCleaner = MediaCleaner(context, screenshotRepository)
    val gameCommunication = GameCommunication(apiService, database, mediaCleaner)
    val datedItemRepository = DatedItemRepository(apiService)
    val nonDatedItemRepository = NonDatedItemRepository(apiService)
    val reminderRepository = ReminderRepository(apiService)
    val notificationRepository = NotificationRepository(apiService)
    val settingsRepository = SettingsRepository(apiService)
}
