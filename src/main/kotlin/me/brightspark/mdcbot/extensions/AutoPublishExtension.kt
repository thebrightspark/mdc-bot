package me.brightspark.mdcbot.extensions

import dev.kord.common.entity.ChannelType
import dev.kord.common.entity.Permission
import dev.kord.core.event.message.MessageCreateEvent
import dev.kord.gateway.Intent
import dev.kord.rest.request.RestRequestException
import dev.kordex.core.checks.isNotBot
import dev.kordex.core.extensions.event
import dev.kordex.core.utils.getJumpUrl
import me.brightspark.mdcbot.properties.Property
import me.brightspark.mdcbot.service.LoggingService

class AutoPublishExtension : BaseExtension("auto-publish") {
	override suspend fun setup() {
		intents(Intent.GuildMessages)

		event<MessageCreateEvent> {
			check { isNotBot() }
			check { botHasPermissions(Permission.ManageChannels) }
			checkIf { event.message.channel.asChannel().type == ChannelType.GuildNews }
			checkIf { propContainsChannelOrParentCategory(Property.AUTO_PUBLISH_CHANNELS, event.message.channel) }
			action {
				val message = event.message
				val channel = message.channel
				log.info { "Auto-publishing message ${message.id} in channel ${channel.id}" }

				try {
					message.publish()
				} catch (e: RestRequestException) {
					log.error(e) { "Error trying to publish message ${message.id} in channel ${channel.id}" }
					LoggingService.log(
						"Error trying to publish message ${message.getJumpUrl()} (`${message.id}`) in ${channel.mention} (`${channel.id}`) due to:\n`${e.error}`"
					)
				}
			}
		}
	}
}
