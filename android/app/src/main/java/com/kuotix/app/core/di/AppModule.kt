package com.kuotix.app.core.di

import android.content.Context
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.database.CategoryDao
import com.kuotix.app.core.database.ExchangeRateDao
import com.kuotix.app.core.database.KuotixDatabase
import com.kuotix.app.core.database.TransactionDao
import com.kuotix.app.core.network.AuthInterceptor
import com.kuotix.app.core.network.KuotixApi
import com.kuotix.app.core.network.resolveApiBaseUrl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: AuthInterceptor): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl(resolveApiBaseUrl())
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideApi(retrofit: Retrofit): KuotixApi = retrofit.create(KuotixApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KuotixDatabase {
        return Room.databaseBuilder(context, KuotixDatabase::class.java, "kuotix.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideExchangeRateDao(db: KuotixDatabase): ExchangeRateDao = db.exchangeRateDao()

    @Provides
    fun provideCategoryDao(db: KuotixDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: KuotixDatabase): TransactionDao = db.transactionDao()
}