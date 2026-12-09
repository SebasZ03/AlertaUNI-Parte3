package com.erns.alertauni.data.di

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
}
