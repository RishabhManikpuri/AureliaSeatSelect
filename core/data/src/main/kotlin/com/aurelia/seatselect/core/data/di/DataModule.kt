package com.aurelia.seatselect.core.data.di

import com.aurelia.seatselect.core.data.repository.DefaultFlightRepository
import com.aurelia.seatselect.core.data.repository.InMemoryHoldRepository
import com.aurelia.seatselect.core.data.source.DemoFlightDataSource
import com.aurelia.seatselect.core.data.source.FlightDataSource
import com.aurelia.seatselect.core.domain.repository.FlightRepository
import com.aurelia.seatselect.core.domain.repository.HoldRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** The dispatcher for blocking/disk/network work. Injected so tests can swap in a test dispatcher. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Binds the domain contracts to this layer's implementations. The only place they are chosen. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DataModule {
    @Binds fun flightRepository(impl: DefaultFlightRepository): FlightRepository
    @Binds fun holdRepository(impl: InMemoryHoldRepository): HoldRepository
    @Binds fun flightDataSource(impl: DemoFlightDataSource): FlightDataSource
}

@Module
@InstallIn(SingletonComponent::class)
internal object DispatchersModule {
    @Provides @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO
}
