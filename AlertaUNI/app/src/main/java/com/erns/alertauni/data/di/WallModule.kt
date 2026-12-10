package com.erns.alertauni.data.di

import com.erns.alertauni.data.local.NoPendingPostSource
import com.erns.alertauni.data.local.PendingPostSource
import com.erns.alertauni.data.remote.PostRealtimeSource
import com.erns.alertauni.data.remote.SupabasePostRealtimeSource
import com.erns.alertauni.data.session.ActiveUserSource
import com.erns.alertauni.data.session.SharedSessionUserSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Enlaces del módulo de muros y cursos (integrante 2). */
@Module
@InstallIn(SingletonComponent::class)
abstract class WallModule {
    @Binds
    abstract fun bindActiveUserSource(impl: SharedSessionUserSource): ActiveUserSource

    @Binds
    abstract fun bindPostRealtimeSource(impl: SupabasePostRealtimeSource): PostRealtimeSource

    /** El integrante 1 reemplaza este enlace por su fuente Room. */
    @Binds
    abstract fun bindPendingPostSource(impl: NoPendingPostSource): PendingPostSource
}
