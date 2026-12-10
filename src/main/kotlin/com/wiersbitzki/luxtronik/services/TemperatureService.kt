package com.wiersbitzki.luxtronik.services

import com.wiersbitzki.luxtronik.DataService
import com.wiersbitzki.luxtronik.DataService.Navigation
import io.ktor.client.plugins.websocket.receiveDeserialized
import org.koin.core.annotation.Single

private const val CELSIUS_SUFFIX = "°C"
private const val KELVIN_SUFFIX = "K"

@Single
class TemperatureService(
    private val websocketService: WebsocketService
) : DataService {

    override suspend fun data(): Map<String, Any> =
        websocketService.retrieveData { result ->
            receiveDeserialized<Navigation>()
                .let {
                    val temperaturen = receiveContent(it.temperaturenId)
                    val smartHomeInterface = receiveContent(it.smartHomeInterfaceId)
                    result["vorlauf"] = temperaturen.readDouble("Vorlauf", CELSIUS_SUFFIX)
                    result["ruecklauf"] = temperaturen.readDouble("Rücklauf", CELSIUS_SUFFIX)
                    result["ruecklaufSoll"] = temperaturen.readDouble("Rückl.-Soll", CELSIUS_SUFFIX)
                    result["ruecklaufOffset"] = if (smartHomeInterface.readValue("Modus Heizen") == "Offset")
                        smartHomeInterface.readDouble("Offset Heizen", KELVIN_SUFFIX) else 0.0
                    result["heissgas"] = temperaturen.readDouble("Heissgas", CELSIUS_SUFFIX)
                    result["aussentemperatur"] = temperaturen.readDouble("Außentemperatur", CELSIUS_SUFFIX)
                    result["mitteltemperatur"] = temperaturen.readDouble("Mitteltemperatur", CELSIUS_SUFFIX)
                    result["warmwasserIst"] = temperaturen.readDouble("Warmwasser-Ist", CELSIUS_SUFFIX)
                    result["warmwasserSoll"] = temperaturen.readDouble("Warmwasser-Soll", CELSIUS_SUFFIX)
                    result["solarkollektor"] = temperaturen.readDouble("Solarkollektor", CELSIUS_SUFFIX)
                    result["solarspeicher"] = temperaturen.readDouble("Solarspeicher", CELSIUS_SUFFIX)
                }
        }.also { logger.info(it.toString()) }

    private val Navigation.temperaturenId
        get() = readNavigationId("Informationen", "Temperaturen")

    private val Navigation.smartHomeInterfaceId
        get() = readNavigationId("Informationen", "Smart Home Interface")

}
