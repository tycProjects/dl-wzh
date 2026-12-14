package com.universal.app.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Lance un jeu dans un émulateur externe en lui transmettant l'URI du fichier. */
object ExternalLauncher {
    sealed interface Result {
        data object Launched : Result
        data object LaunchedWithoutGame : Result
        data class NotInstalled(val engine: ExternalEngine) : Result
        data class Failed(val message: String) : Result
    }

    /** Tentatives dans l'ordre : l'intent propre à l'émulateur, puis une ouverture générique du fichier. */
    fun buildIntents(engine: ExternalEngine, pkg: String, uri: Uri): List<Intent> {
        fun base(action: String) = Intent(action).apply {
            data = uri
            // Droit de lecture sur le fichier pour l'application cible.
            clipData = ClipData.newRawUri("game", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val primary = base(engine.action).apply {
            val cls = engine.activity
            if (cls != null) setClassName(pkg, cls) else setPackage(pkg)
            engine.extras.forEach { (k, v) -> putExtra(k, v.replace("{uri}", uri.toString())) }
        }
        val generic = base(Intent.ACTION_VIEW).apply { setPackage(pkg) }
        return listOf(primary, generic)
    }

    /** Ouvre le fichier avec n'importe quelle application choisie par l'utilisateur (sélecteur Android). */
    fun openWith(context: Context, game: Game): Result {
        val uri = Uri.parse(game.uri)
        val view = Intent(Intent.ACTION_VIEW).apply {
            data = uri
            clipData = ClipData.newRawUri("game", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(view, "Ouvrir « ${game.title} » avec…")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(chooser)
            Result.Launched
        } catch (e: ActivityNotFoundException) {
            Result.Failed("Aucune application ne peut ouvrir ce fichier.")
        } catch (e: SecurityException) {
            Result.Failed("Accès au fichier refusé. Réimporte le jeu puis réessaie.")
        } catch (e: Exception) {
            Result.Failed(e.message ?: "Ouverture impossible.")
        }
    }

    fun launch(context: Context, engine: ExternalEngine, game: Game): Result {
        val pkg = engine.installedPackage(context) ?: return Result.NotInstalled(engine)
        val uri = Uri.parse(game.uri)
        runCatching { context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        return try {
            var started = false
            for (intent in buildIntents(engine, pkg, uri)) {
                try {
                    context.startActivity(intent)
                    started = true
                    break
                } catch (e: ActivityNotFoundException) {
                    // Cette variante n'existe pas dans cette version de l'émulateur : on essaie la suivante.
                }
            }
            if (!started) throw ActivityNotFoundException()
            Result.Launched
        } catch (e: ActivityNotFoundException) {
            // L'activité attendue n'existe pas dans cette version : on ouvre au moins l'émulateur.
            val fallback = context.packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (fallback == null) {
                Result.Failed("${engine.name} est installé mais ne peut pas être ouvert.")
            } else {
                runCatching { context.startActivity(fallback) }
                    .fold({ Result.LaunchedWithoutGame }, { Result.Failed(it.message ?: "Lancement impossible.") })
            }
        } catch (e: SecurityException) {
            Result.Failed("${engine.name} a refusé l'accès au fichier. Réimporte le jeu puis réessaie.")
        } catch (e: Exception) {
            Result.Failed(e.message ?: "Lancement impossible.")
        }
    }
}
