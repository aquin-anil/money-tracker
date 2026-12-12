package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.FinancialBookEntity
import com.example.data.local.SubcategoryEntity
import com.example.data.model.BookType
import com.example.data.model.TransactionType
import com.example.ui.components.FintechCard
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.PennyTrackThemeTokens
import com.example.ui.viewmodel.PennyTrackUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BooksCategoriesScreen(
    state: PennyTrackUiState,
    onBack: () -> Unit,
    onSwitchBook: (Long) -> Unit,
    onCreateBook: (name: String, type: BookType, colorHex: Long) -> Unit,
    onDeleteBook: (FinancialBookEntity) -> Unit,
    onCreateCategory: (name: String, type: TransactionType, colorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onAddSubcategory: (categoryId: Long, name: String) -> Unit,
    onDeleteSubcategory: (SubcategoryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = PennyTrackThemeTokens.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddBook by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var subTargetCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    if (showAddBook) {
        CreateBookDialog(
            onDismiss = { showAddBook = false },
            onCreate = { name, type, color ->
                onCreateBook(name, type, color)
                showAddBook = false
            }
        )
    }

    if (showAddCategory) {
        CreateCategoryDialog(
            onDismiss = { showAddCategory = false },
            onCreate = { name, type, color ->
                onCreateCategory(name, type, color)
                showAddCategory = false
            }
        )
    }

    subTargetCategory?.let { cat ->
        var subName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { subTargetCategory = null },
            title = { Text("Add Subcategory to ${cat.name}") },
            text = {
                OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Subcategory Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = {
                    if (subName.isNotBlank()) onAddSubcategory(cat.id, subName.trim())
                    subTargetCategory = null
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { subTargetCategory = null }) { Text("Cancel") } }
        )
    }

    Scaffold(
        modifier = modifier.testTag("books_categories_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Books & Categories", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (selectedTab == 0) showAddBook = true else showAddCategory = true },
                modifier = Modifier.testTag("add_book_or_category_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Financial Books", "Categories").forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        ) { Text(label) }
                    }
                }
            }

            if (selectedTab == 0) {
                items(state.books, key = { it.id }) { book ->
                    val isActive = book.id == state.preferences.activeBookId
                    FintechCard(onClick = { onSwitchBook(book.id) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(book.colorHex).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(book.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Color(book.colorHex))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(book.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${book.type.label}${if (isActive) " • Active" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isActive) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active book", tint = tokens.income)
                            } else if (!book.isDefault) {
                                IconButton(onClick = { onDeleteBook(book) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete book", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            } else {
                items(state.categories, key = { it.id }) { cat ->
                    val subs = state.subcategories.filter { it.categoryId == cat.id }
                    FintechCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(cat.colorHex).copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(categoryIconFor(cat.name), contentDescription = cat.name, tint = Color(cat.colorHex), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${cat.type.label} • ${if (cat.isDefault) "Default" else "Custom"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { subTargetCategory = cat }) { Text("+ Sub") }
                            if (!cat.isDefault) {
                                IconButton(onClick = { onDeleteCategory(cat) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (subs.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                subs.forEach { sub ->
                                    InputChip(
                                        selected = false,
                                        onClick = { onDeleteSubcategory(sub) },
                                        label = { Text(sub.name) },
                                        trailingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateBookDialog(
    onDismiss: () -> Unit,
    onCreate: (String, BookType, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(BookType.PERSONAL) }
    val palette = listOf(0xFF10D9A0L, 0xFF22D3EEL, 0xFFF59E0BL, 0xFFA78BFAL, 0xFFEC4899L)
    var colorHex by remember { mutableLongStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Financial Book") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Book Name (e.g. Family Budget)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("book_name_input"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookType.entries.forEach { bt ->
                        FilterChip(selected = type == bt, onClick = { type = bt }, label = { Text(bt.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { c ->
                        FilterChip(selected = colorHex == c, onClick = { colorHex = c }, label = {
                            Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(Color(c)))
                        })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name.ifBlank { type.label }, type, colorHex) }, modifier = Modifier.testTag("save_book_button")) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (String, TransactionType, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    val palette = listOf(0xFFFB923CL, 0xFF38BDF8L, 0xFF34D399L, 0xFFF472B6L, 0xFF818CF8L)
    var colorHex by remember { mutableLongStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { c ->
                        FilterChip(selected = colorHex == c, onClick = { colorHex = c }, label = {
                            Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(Color(c)))
                        })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name.ifBlank { "Custom" }, type, colorHex) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
