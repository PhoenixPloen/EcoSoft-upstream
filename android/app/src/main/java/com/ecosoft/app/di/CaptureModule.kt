package com.ecosoft.app.di

import android.content.Context
import androidx.room.Room
import com.ecosoft.app.core.network.CatalogApi
import com.ecosoft.app.core.network.MunicipalApi
import com.ecosoft.app.core.network.NotificationsApi
import com.ecosoft.app.core.network.ReportApi
import com.ecosoft.app.data.catalog.CatalogRepositoryImpl
import com.ecosoft.app.data.drafts.CatalogCacheDao
import com.ecosoft.app.data.drafts.DraftReportDao
import com.ecosoft.app.data.drafts.EcoDatabase
import com.ecosoft.app.data.drafts.RoomDraftRepository
import com.ecosoft.app.data.municipal.MunicipalRepositoryImpl
import com.ecosoft.app.data.notifications.NotificationsRepositoryImpl
import com.ecosoft.app.data.location.FusedLocationProvider
import com.ecosoft.app.data.location.LocationProvider
import com.ecosoft.app.data.reports.ReportRepositoryImpl
import com.ecosoft.app.data.sync.AndroidConnectivityObserver
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.data.sync.ReportSyncScheduler
import com.ecosoft.app.data.sync.SyncTrigger
import com.ecosoft.app.data.reports.ReportsQueryRepositoryImpl
import com.ecosoft.app.domain.repository.MunicipalRepository
import com.ecosoft.app.domain.repository.NotificationsRepository
import com.ecosoft.app.domain.repository.ReportsQueryRepository
import com.ecosoft.app.data.vision.ImageLabelerClient
import com.ecosoft.app.data.vision.MlKitImageLabelerClient
import com.ecosoft.app.domain.repository.CatalogRepository
import com.ecosoft.app.domain.repository.DraftRepository
import com.ecosoft.app.domain.repository.ReportRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UploadHttpClient

@Module
@InstallIn(SingletonComponent::class)
object CaptureProvidesModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): EcoDatabase =
        Room.databaseBuilder(context, EcoDatabase::class.java, EcoDatabase.NAME)
            .addMigrations(EcoDatabase.MIGRATION_1_2, EcoDatabase.MIGRATION_2_3, EcoDatabase.MIGRATION_3_4)
            .build()

    @Provides
    fun provideDraftDao(database: EcoDatabase): DraftReportDao = database.draftReportDao()

    @Provides
    fun provideCatalogCacheDao(database: EcoDatabase): CatalogCacheDao = database.catalogCacheDao()

    @Provides
    @Singleton
    fun provideCatalogApi(retrofit: Retrofit): CatalogApi = retrofit.create(CatalogApi::class.java)

    @Provides
    @Singleton
    fun provideReportApi(retrofit: Retrofit): ReportApi = retrofit.create(ReportApi::class.java)

    @Provides
    @Singleton
    fun provideMunicipalApi(retrofit: Retrofit): MunicipalApi =
        retrofit.create(MunicipalApi::class.java)

    @Provides
    @Singleton
    fun provideNotificationsApi(retrofit: Retrofit): NotificationsApi =
        retrofit.create(NotificationsApi::class.java)

    /**
     * Separate client for presigned PUTs: the storage signature authorizes the
     * request, so our Authorization header and refresh authenticator must NOT
     * run for it.
     */
    @Provides
    @Singleton
    @UploadHttpClient
    fun provideUploadHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CaptureBindingsModule {

    @Binds
    @Singleton
    abstract fun bindDraftRepository(impl: RoomDraftRepository): DraftRepository

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindImageLabeler(impl: MlKitImageLabelerClient): ImageLabelerClient

    @Binds
    @Singleton
    abstract fun bindLocationProvider(impl: FusedLocationProvider): LocationProvider

    @Binds
    @Singleton
    abstract fun bindReportRepository(impl: ReportRepositoryImpl): ReportRepository

    @Binds
    @Singleton
    abstract fun bindReportsQueryRepository(impl: ReportsQueryRepositoryImpl): ReportsQueryRepository

    @Binds
    @Singleton
    abstract fun bindConnectivityObserver(impl: AndroidConnectivityObserver): ConnectivityObserver

    @Binds
    @Singleton
    abstract fun bindMunicipalRepository(impl: MunicipalRepositoryImpl): MunicipalRepository

    @Binds
    @Singleton
    abstract fun bindNotificationsRepository(
        impl: NotificationsRepositoryImpl,
    ): NotificationsRepository

    @Binds
    @Singleton
    abstract fun bindSyncTrigger(impl: ReportSyncScheduler): SyncTrigger
}
