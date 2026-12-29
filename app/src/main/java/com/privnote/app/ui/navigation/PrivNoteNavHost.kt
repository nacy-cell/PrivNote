package com.privnote.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.privnote.app.feature.editor.EditorRoute
import com.privnote.app.feature.notes.NotesRoute
import com.privnote.app.feature.search.SearchRoute
import com.privnote.app.feature.trash.TrashRoute

object Routes {
    const val NOTES = "notes"
    const val SEARCH = "search"
    const val TRASH = "trash"
    const val EDITOR = "editor/{noteId}?edit={edit}"

    fun editor(noteId: String, startEdit: Boolean = false): String = "editor/$noteId?edit=$startEdit"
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
            )
        }
        composable(Routes.SEARCH) {
            SearchRoute(
                onBack = { navController.popBackStack() },
                onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId)) },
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
    }
}
