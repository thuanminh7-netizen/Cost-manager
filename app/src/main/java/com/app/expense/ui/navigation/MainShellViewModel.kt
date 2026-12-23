package com.app.expense.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.usecase.DeleteTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainShellViewModel @Inject constructor(
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
) : ViewModel() {

    fun restoreTransaction(transaction: Transaction) {
        viewModelScope.launch {
            deleteTransactionUseCase.restore(transaction)
        }
    }
}
