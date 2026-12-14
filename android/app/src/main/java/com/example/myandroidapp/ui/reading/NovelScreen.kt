package com.example.myandroidapp.ui.reading

import androidx.compose.runtime.Composable

@Composable
fun NovelScreen(
    onOpenDetail: (Int, String, String) -> Unit,
    onOpenSearch: () -> Unit = {},
) {
    ModuleContentList(
        title = "小说",
        mid = 2,
        onItemTap = { id, name, pic ->
            onOpenDetail(id, name, pic)
        },
        onOpenSearch = onOpenSearch,
    )
}
