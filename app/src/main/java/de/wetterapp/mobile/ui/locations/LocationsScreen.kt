package de.wetterapp.mobile.ui.locations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.wetterapp.mobile.domain.Place
import de.wetterapp.mobile.ui.MainViewModel
import de.wetterapp.mobile.ui.components.IconCircleButton
import de.wetterapp.mobile.ui.components.LoadingBox
import de.wetterapp.mobile.ui.components.ScreenCard
import de.wetterapp.mobile.ui.components.SectionTitle
import de.wetterapp.mobile.ui.components.SubScreen
import de.wetterapp.mobile.ui.components.ThinDivider
import de.wetterapp.mobile.ui.icons.AppIcons
import de.wetterapp.mobile.ui.theme.WColors
import de.wetterapp.mobile.ui.theme.WType

@Composable
fun LocationsScreen(vm: MainViewModel, focusSearch: Boolean, onBack: () -> Unit, onRequestLocation: () -> Unit) {
    val search by vm.search.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val gps by vm.gpsPlace.collectAsStateWithLifecycle()
    val state by vm.dashboard.collectAsStateWithLifecycle()
    val locating by vm.locating.collectAsStateWithLifecycle()
    val message by vm.locationMessage.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val selectedId = state.place?.id

    LaunchedEffect(focusSearch) { if (focusSearch) runCatching { focus.requestFocus() } }

    SubScreen("Orte", onBack, subtitle = "Suche weltweit nach Städten, Gemeinden oder Postleitzahl", bottomPadding = 24.dp) {
        item {
            ScreenCard {
                OutlinedTextField(
                    value = search.query,
                    onValueChange = vm::onQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text("Ort oder PLZ, z. B. Garmisch oder 82467") },
                    leadingIcon = { Icon(AppIcons.Search, null, tint = WColors.TextSecondary) },
                    trailingIcon = {
                        if (search.query.isNotEmpty()) IconCircleButton(AppIcons.Close, "Leeren", { vm.onQuery("") }, size = 36.dp)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = WColors.Accent, unfocusedBorderColor = WColors.CardBorder, cursorColor = WColors.Accent),
                )
                if (search.loading) LoadingBox(text = "Suche …")
                search.error?.takeIf { !search.loading && search.query.length >= 2 }?.let { Text(it, style = WType.Meta, modifier = Modifier.padding(top = 8.dp)) }
                search.results.forEachIndexed { i, p ->
                    if (i == 0) Spacer(Modifier.padding(top = 6.dp))
                    if (i > 0) ThinDivider()
                    PlaceRow(
                        place = p,
                        selected = false,
                        trailing = {
                            IconCircleButton(AppIcons.Plus, "Zu Favoriten hinzufügen", { vm.addFavorite(p) }, size = 36.dp, tint = WColors.AccentLight)
                        },
                        onClick = {
                            vm.select(p)
                            vm.onQuery("")
                            keyboard?.hide()
                            onBack()
                        },
                    )
                }
                Text("Ortssuche: Open-Meteo Geocoding (GeoNames, CC BY 4.0)", style = WType.Caption, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item { SectionTitle("Aktueller Standort") }
        item {
            ScreenCard {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                        if (vm.container.places.hasLocationPermission()) {
                            vm.selectCurrentLocation()
                            onBack()
                        } else onRequestLocation()
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.MyLocation, null, tint = WColors.Pin, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(gps?.title ?: "Standort verwenden", style = WType.Row)
                        Text(
                            when {
                                locating -> "Standort wird ermittelt …"
                                !vm.container.places.hasLocationPermission() -> "Tippen, um die Standortfreigabe zu erteilen (genau oder ungefähr)"
                                selectedId == Place.CURRENT_LOCATION_ID -> "Aktiv"
                                else -> "Tippen zum Auswählen"
                            },
                            style = WType.Caption,
                        )
                    }
                    if (selectedId == Place.CURRENT_LOCATION_ID) Icon(AppIcons.StarFilled, "Ausgewählt", tint = WColors.Sun, modifier = Modifier.size(18.dp))
                }
                message?.let { Text(it, style = WType.Caption.copy(color = WColors.Sun)) }
            }
        }
        item { SectionTitle("Meine Orte") }
        if (favorites.isEmpty()) {
            item { ScreenCard { Text("Noch keine Orte gespeichert. Suche oben nach einem Ort und tippe auf +.", style = WType.Meta) } }
        } else {
            itemsIndexed(favorites, key = { _, p -> p.id }) { i, p ->
                ScreenCard {
                    PlaceRow(
                        place = p,
                        selected = p.id == selectedId,
                        trailing = {
                            Row {
                                IconCircleButton(AppIcons.ChevronUp, "Nach oben", { vm.move(p.id, -1) }, size = 34.dp, tint = if (i == 0) WColors.Track else WColors.TextSecondary)
                                IconCircleButton(AppIcons.ChevronDown, "Nach unten", { vm.move(p.id, 1) }, size = 34.dp, tint = if (i == favorites.lastIndex) WColors.Track else WColors.TextSecondary)
                                IconCircleButton(AppIcons.Trash, "Entfernen", { vm.removeFavorite(p.id) }, size = 34.dp, tint = WColors.HighRed)
                            }
                        },
                        onClick = { vm.select(p); onBack() },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(place: Place, selected: Boolean, trailing: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (selected) AppIcons.StarFilled else AppIcons.Pin, null, tint = if (selected) WColors.Sun else WColors.Pin, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(place.name, style = WType.Row)
            Text(
                listOfNotNull(place.postcode, place.region, place.country).distinct().joinToString(" • "),
                style = WType.Caption,
            )
        }
        trailing()
    }
}
