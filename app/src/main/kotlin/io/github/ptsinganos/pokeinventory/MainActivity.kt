package io.github.ptsinganos.pokeinventory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dagger.hilt.android.AndroidEntryPoint
import io.github.ptsinganos.pokeinventory.domain.CollectionLayoutRepository
import io.github.ptsinganos.pokeinventory.domain.DeletionUndo
import io.github.ptsinganos.pokeinventory.domain.EntryPreferencesRepository
import io.github.ptsinganos.pokeinventory.domain.InventoryOperations
import io.github.ptsinganos.pokeinventory.feature.collection.CollectionRoute
import io.github.ptsinganos.pokeinventory.feature.collection.CollectionViewModel
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var operations: InventoryOperations

    @Inject lateinit var preferences: EntryPreferencesRepository

    @Inject lateinit var layouts: CollectionLayoutRepository

    @Inject lateinit var deletionUndo: DeletionUndo

    private val collection: CollectionViewModel by viewModels {
        viewModelFactory {
            initializer { CollectionViewModel(operations, preferences, deletionUndo, layouts) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    CollectionRoute(collection)
                }
            }
        }
    }
}
