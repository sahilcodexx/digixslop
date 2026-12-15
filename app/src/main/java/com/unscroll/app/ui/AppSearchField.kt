package com.unscroll.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.unscroll.app.domain.AppUsage

internal fun matchesAppSearch(app: AppUsage,query: String): Boolean {
    val term=query.trim()
    return app.label.contains(term,true) || app.packageName.contains(term,true)
}

@Composable internal fun AppSearchField(value: String,change: (String)->Unit) {
    val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    TextField(value=value,onValueChange=change,placeholder={Text("Search apps")},
        leadingIcon={Icon(Icons.Rounded.Search,null)},
        trailingIcon={if(value.isNotEmpty()) IconButton(onClick={change("")}) { Icon(Icons.Rounded.Close,"Clear search") }},
        singleLine=true,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
        keyboardActions=KeyboardActions(onSearch={keyboard?.hide();focus.clearFocus()}),
        colors=flatTextFieldColors(),shape=MaterialTheme.shapes.large,
        modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).semantics { contentDescription="Search apps" })
}
