package me.brightspark.mdcbot

import dev.kordex.core.ExtensibleBot
import dev.kordex.core.checks.inGuild
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import me.brightspark.mdcbot.database.DbConnection
import me.brightspark.mdcbot.extensions.*

val COROUTINE_SCOPE = CoroutineScope(Dispatchers.Default)
val IO_SCOPE = CoroutineScope(Dispatchers.IO)

suspend fun main() {
	Config.read()
	DbConnection.connect()

	ExtensibleBot(Config.token) {
		intents(addDefaultIntents = false, addExtensionIntents = true) {}
		applicationCommands {
			slashCommandCheck { inGuild(Config.guildId) }
			defaultScope.limitToGuild(Config.guildId) // Just in-case I miss any
		}
		extensions {
			sentry {
				enableIfDSN(Config.Sentry.dsn)
				environment = if (Config.Sentry.dev) "dev" else "production"
			}
			add(::AutoPublishExtension)
			add(::ConfigurationExtension)
			add(::DeleteSusFilesExtension)
			add(::DevChannelExtension)
			add(::ForumFormsExtension)
			add(::ForumHelperExtension)
		}
	}.start()
}
