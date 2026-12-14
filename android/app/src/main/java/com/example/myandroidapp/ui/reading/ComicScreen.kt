package com.example.myandroidapp.ui.reading

import androidx.compose.runtime.Composable

@Composable
fun ComicScreen(
    onOpenDetail: (Int, String, String) -> Unit,
    onOpenSearch: () -> Unit = {},
) {
    ModuleContentList(
        title = "漫画",
        mid = 12,
        onItemTap = { id, name, pic ->
            onOpenDetail(id, name, pic)
        },
        onOpenSearch = onOpenSearch,
    )
}
