package com.despesas.gestor.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector

/** Rotas de navegação da app. */
object Routes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val CATEGORY_DETAIL = "category/{categoryId}"
    const val RECEIPT_DETAIL = "receipt/{receiptId}"
    const val RECEIPT_EDIT = "receipt/{receiptId}/edit"
    const val CAPTURE = "capture"
    const val FIXED = "fixed"
    const val BALANCE = "balance"
    const val SETTINGS = "settings"
    const val SHOPPING = "shopping"
    const val WEEKLY = "weekly"
    const val GOALS = "goals"
    const val STATEMENT = "statement"
    const val TRANSFERS = "transfers"
    const val SHOPPING_DETAIL = "shopping/{listId}"

    fun categoryDetail(categoryId: String) = "category/$categoryId"
    fun receiptDetail(receiptId: Long) = "receipt/$receiptId"
    fun receiptEdit(receiptId: Long) = "receipt/$receiptId/edit"
    fun shoppingDetail(listId: Long) = "shopping/$listId"
}

/** Separadores principais (barra inferior no telemóvel, lateral no PC). */
enum class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME(Routes.HOME, "Início", Icons.Outlined.Home),
    WEEKLY(Routes.WEEKLY, "Semana", Icons.Outlined.CalendarViewWeek),
    FIXED(Routes.FIXED, "Contas", Icons.Outlined.ReceiptLong),
    SHOPPING(Routes.SHOPPING, "Compras", Icons.Outlined.ShoppingCart)
}
