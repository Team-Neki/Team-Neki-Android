package com.neki.android.feature.event.impl.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.neki.android.core.designsystem.ui.theme.NekiTheme
import com.neki.android.core.navigation.main.EntryProviderInstaller
import com.neki.android.feature.event.api.EventNavKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(ActivityRetainedComponent::class)
object EventEntryProviderModule {

    @IntoSet
    @Provides
    fun provideEventEntryBuilder(): EntryProviderInstaller = {
        entry<EventNavKey.EventMain> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NekiTheme.colorScheme.white),
            )
        }
    }
}
