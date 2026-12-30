package com.privnote.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.privnote.app.feature.editor.EditorRoute
import com.privnote.app.feature.notes.NotesRoute
import com.privnote.app.feature.search.SearchRoute
import com.privnote.app.feature.settings.SettingsRoute
import com.privnote.app.feature.trash.TrashRoute

object Routes {
    const val HIGHLIGHT_SEPARATOR = "\u001F"
    const val NOTES = "notes"
    const val SEARCH = "search"
    const val TRASH = "trash"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{noteId}?edit={edit}&line={line}&highlight={highlight}"

    fun editor(
        noteId: String,
        startEdit: Boolean = false,
        line: Int = -1,
        highlight: String = "",
    ): String {
        val base = "editor/$noteId?edit=$startEdit&line=$line"
        return if (highlight.isEmpty()) base else "$base&highlight=${Uri.encode(highlight)}"
    }
}

@Composable
fun PrivNoteNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.NOTES) {
        composable(Routes.NOTES) {
            NotesRoute(
                onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId)) },
                onCreateNote = { noteId -> navController.navigate(Routes.editor(noteId, startEdit = true)) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenTrash = { navController.navigate(Routes.TRASH) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SEARCH) {
            SearchRoute(
                onBack = { navController.popBackStack() },
                onOpenNote = { result ->
                    val highlight = result.highlightTerms.joinToString(Routes.HIGHLIGHT_SEPARATOR)
                    navController.navigate(
                        Routes.editor(
                            noteId = result.id,
                            line = result.matchedLine,
                            highlight = highlight,
                        ),
                    )
                },
            )
        }
        composable(
            route = Routes.EDITOR,
            arguments = listOf(
                navArgument("noteId") { type = NavType.StringType },
                navArgument("edit") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("line") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("highlight") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) {
            EditorRoute(
                onBack = { navController.popBackStack() },
                onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId)) },
            )
        }
        composable(Routes.TRASH) {
            TrashRoute(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(onBack = { navController.popBackStack() })
        }
    }
}
