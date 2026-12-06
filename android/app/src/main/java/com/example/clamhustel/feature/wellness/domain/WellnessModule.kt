package com.example.clamhustel.feature.wellness.domain

import com.example.clamhustel.feature.wellness.data.remote.WellnessApiService
import com.example.clamhustel.feature.wellness.data.remote.WellnessRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WellnessModule {

    @Binds
    @Singleton
    abstract fun bindWellnessRepository(impl: WellnessRepositoryImpl): WellnessRepository

    companion object {
        @Provides
        @Singleton
        fun provideWellnessApiService(retrofit: Retrofit): WellnessApiService {
            return retrofit.create(WellnessApiService::class.java)
        }
    }
}
