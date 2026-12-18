package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.FreshCartDatabase
import com.example.data.local.ShoppingRepository
import com.example.ui.ShoppingDashboardScreen
import com.example.ui.ShoppingViewModel
import com.example.ui.theme.FreshCartTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FreshCartTheme {
                val shoppingViewModel: ShoppingViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dao = FreshCartDatabase.getInstance(app).shoppingDao()
                            ShoppingViewModel(ShoppingRepository(dao))
                        }
                    },
                )
                ShoppingDashboardScreen(viewModel = shoppingViewModel)
            }
        }
    }
}
