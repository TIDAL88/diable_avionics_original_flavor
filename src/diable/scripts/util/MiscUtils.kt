package diable.scripts.util

import com.fs.starfarer.api.Global
import com.fs.starfarer.api.fleet.FleetMemberAPI


fun syncVariant(member: FleetMemberAPI?, rebuild: Boolean) {
    val campaignUi = Global.getSector()?.campaignUI
    val dialog = campaignUi?.currentInteractionDialog
    val coreUI = dialog?.let { ReflectionUtils.invoke(it, "getCoreUI") }
        ?: campaignUi?.let { ReflectionUtils.invoke(it, "getCore") }
    val refit = coreUI?.let { ReflectionUtils.invoke(it, "getCurrentTab") }
    val variantPanel = refit?.let { ReflectionUtils.invoke(it, "getRefitPanel") }
    if (rebuild) {
        val index = variantPanel?.let { ReflectionUtils.invoke(it, "getFleetMemberIndex") } as? Int
        variantPanel?.let { ReflectionUtils.invoke(it, "setForceSetMemberNextCall", true) }
        variantPanel?.let { ReflectionUtils.invoke(it, "setFleetMember", member, index, 90.0f) }
        variantPanel?.let { ReflectionUtils.invoke(it, "recreateUI") }
    } else {
        variantPanel?.let { ReflectionUtils.invoke(it, "syncWithCurrentVariant") }
    }
}