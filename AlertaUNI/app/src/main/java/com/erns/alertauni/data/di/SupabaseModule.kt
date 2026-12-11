package com.erns.alertauni.data.di

import com.erns.alertauni.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {
    @Provides @Singleton
    fun provideSupabaseClient(): SupabaseClient {
        check(BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_PUBLIC_KEY.isNotBlank()) {
            "Configura SUPABASE_URL y SUPABASE_PUBLIC_KEY en local.properties."
        }
        return createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLIC_KEY) {
            requestTimeout = 30.seconds
            httpEngine = io.ktor.client.engine.okhttp.OkHttp.create {
                config {
                    readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                }
            }
            install(Functions)
            install(Auth)
            install(Postgrest)
            install(Realtime) {
                heartbeatInterval = 6.seconds
                reconnectDelay = 2.seconds
            }
        }
    }
}
