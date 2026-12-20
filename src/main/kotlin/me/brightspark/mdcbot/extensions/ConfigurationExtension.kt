package me.brightspark.mdcbot.extensions

import dev.kord.common.entity.ChannelType
import dev.kord.core.behavior.GuildBehavior
import dev.kord.core.behavior.UserBehavior
import dev.kordex.core.commands.Arguments
import dev.kordex.core.commands.application.slash.SlashCommand
import dev.kordex.core.commands.application.slash.ephemeralSubCommand
import dev.kordex.core.commands.application.slash.group
import dev.kordex.core.commands.converters.impl.channel
import dev.kordex.core.commands.converters.impl.optionalChannel
import dev.kordex.core.commands.converters.impl.optionalRole
import dev.kordex.core.extensions.ephemeralSlashCommand
import dev.kordex.core.types.EphemeralInteractionContext
import i18n.Translations
import me.brightspark.mdcbot.properties.Property
import me.brightspark.mdcbot.service.LoggingService
import me.brightspark.mdcbot.service.PropertyService
import me.brightspark.mdcbot.util.respondEmbed
import me.brightspark.mdcbot.util.respondSimple

class ConfigurationExtension : BaseExtension("configuration") {
	override suspend fun setup() {
		ephemeralSlashCommand {
			name = Translations.Config.Command.name
			description = Translations.Config.Command.desc
			mdcGuild()
			userRequiresAdminPermission()

			ephemeralSubCommand {
				name = Translations.Config.Command.List.name
				description = Translations.Config.Command.List.desc

				action {
					respondEmbed {
						Property.ALL.forEach { prop ->
							field(prop.nameTranslated, true) {
								val rawValue = PropertyService.getRaw(prop)
								val value = prop.deserialiseToDisplayString(guild!!, rawValue)
								Translations.Config.Command.List.Response.success.translate(value, rawValue)
							}
						}
					}
				}
			}

			setListPropertyCommand(
				::ChannelsAutoPublishAddArguments,
				::ChannelsAutoPublishRemoveArguments,
				{ it.channel.id },
				{ it.channel.id },
				Property.AUTO_PUBLISH_CHANNELS
			)

			setPropertyCommand(::CategoryDevArguments, Property.CATEGORY_DEV) { it.category?.id }

			setPropertyCommand(::ChannelJobsForumArguments, Property.CHANNEL_JOBS_FORUM) { it.channel?.id }

			setPropertyCommand(::ChannelLogsArguments, Property.CHANNEL_LOGS) { it.channel?.id }

			setPropertyCommand(::RoleModeratorArguments, Property.ROLE_MODERATOR) { it.role?.id }
		}
	}

	class ChannelsAutoPublishAddArguments : Arguments() {
		val channel by channel {
			name = Translations.Config.Command.Set.AutoPublish.Add.Arg.Channel.name
			description = Translations.Config.Command.Set.AutoPublish.Add.Arg.Channel.desc
			requireChannelType(ChannelType.GuildNews)
		}
	}

	class ChannelsAutoPublishRemoveArguments : Arguments() {
		val channel by channel {
			name = Translations.Config.Command.Set.AutoPublish.Remove.Arg.Channel.name
			description = Translations.Config.Command.Set.AutoPublish.Remove.Arg.Channel.desc
			requireChannelType(ChannelType.GuildNews)
		}
	}

	class CategoryDevArguments : Arguments() {
		val category by optionalChannel {
			name = Translations.Config.Command.Set.CategoryDev.Arg.Category.name
			description = Translations.Config.Command.Set.CategoryDev.Arg.Category.desc
			requireChannelType(ChannelType.GuildCategory)
		}
	}

	class ChannelJobsForumArguments : Arguments() {
		val channel by optionalChannel {
			name = Translations.Config.Command.Set.ChannelJobsForum.Arg.Channel.name
			description = Translations.Config.Command.Set.ChannelJobsForum.Arg.Channel.desc
			requireChannelType(ChannelType.GuildForum)
		}
	}

	class ChannelLogsArguments : Arguments() {
		val channel by optionalChannel {
			name = Translations.Config.Command.Set.ChannelLogs.Arg.Channel.name
			description = Translations.Config.Command.Set.ChannelLogs.Arg.Channel.desc
			requireChannelType(ChannelType.GuildText)
		}
	}

	class RoleModeratorArguments : Arguments() {
		val role by optionalRole {
			name = Translations.Config.Command.Set.RoleModerator.Arg.Role.name
			description = Translations.Config.Command.Set.RoleModerator.Arg.Role.desc
		}
	}

	private suspend fun <ARGS : Arguments, T> SlashCommand<*, *, *>.setPropertyCommand(
		argumentsSupplier: () -> ARGS,
		property: Property<T>,
		argValueGetter: (ARGS) -> T
	) = ephemeralSubCommand(argumentsSupplier) {
		name = property.name
		description = Translations.Config.Command.Set.Single.desc.withOrdinalPlaceholders(property.description)
		action {
			setProperty(guild!!, user, argValueGetter(arguments), property)
		}
	}

	private suspend fun <T> EphemeralInteractionContext.setProperty(
		guild: GuildBehavior,
		user: UserBehavior,
		value: T,
		property: Property<T>
	) {
		PropertyService.set(property, value)
		val selectedReadable = property.deserialiseToDisplayString(guild, value?.toString())
		LoggingService.log(
			"${property.longNameTranslated} has been set to $selectedReadable (Raw: $value)",
			user.asUser()
		)
		log.info { "Config ${property.id}: Set to $value" }
		respondSimple("${property.longNameTranslated} has been set to $selectedReadable")
	}

	private suspend fun <ADD_ARGS : Arguments, REMOVE_ARGS : Arguments, T> SlashCommand<*, *, *>.setListPropertyCommand(
		argumentsAddSupplier: () -> ADD_ARGS,
		argumentsRemoveSupplier: () -> REMOVE_ARGS,
		addArgValueGetter: (ADD_ARGS) -> T,
		removeArgValueGetter: (REMOVE_ARGS) -> T,
		property: Property<List<T>>
	) {
		group(property.name) {
			description = Translations.Config.Command.Set.List.desc.withOrdinalPlaceholders(property.description)

			ephemeralSubCommand(argumentsAddSupplier) {
				name = Translations.Config.Command.Set.List.Add.name
				description = Translations.Config.Command.Set.List.Add.desc.withOrdinalPlaceholders(property.name)
				action {
					addToListProperty(guild!!, user, addArgValueGetter(arguments), property)
				}
			}

			ephemeralSubCommand(argumentsRemoveSupplier) {
				name = Translations.Config.Command.Set.List.Remove.name
				description = Translations.Config.Command.Set.List.Remove.desc.withOrdinalPlaceholders(property.name)
				action {
					removeFromListProperty(guild!!, user, removeArgValueGetter(arguments), property)
				}
			}
		}
	}

	private suspend fun <T> EphemeralInteractionContext.addToListProperty(
		guild: GuildBehavior,
		user: UserBehavior,
		value: T,
		property: Property<List<T>>
	) {
		val list = PropertyService.get(property)?.toMutableList() ?: mutableListOf()
		list += value
		PropertyService.set(property, list)
		val valueReadable = property.deserialiseToDisplayString(guild, value?.toString())
		LoggingService.log(
			"${property.longNameTranslated} added value $valueReadable (Raw: $value)",
			user.asUser()
		)
		log.info { "Config ${property.id}: Added value $valueReadable" }
		respondSimple("Added $valueReadable to ${property.longNameTranslated}")
	}

	private suspend fun <T> EphemeralInteractionContext.removeFromListProperty(
		guild: GuildBehavior,
		user: UserBehavior,
		value: T,
		property: Property<List<T>>
	) {
		val list = PropertyService.get(property)?.toMutableList() ?: mutableListOf()
		list -= value
		PropertyService.set(property, list)
		val valueReadable = property.deserialiseToDisplayString(guild, value?.toString())
		LoggingService.log(
			"${property.longNameTranslated} removed value $valueReadable (Raw: $value)",
			user.asUser()
		)
		log.info { "Config ${property.id}: Removed value $valueReadable" }
		respondSimple("Removed $valueReadable from ${property.longNameTranslated}")
	}
}
