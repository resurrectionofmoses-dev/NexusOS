package com.example.service.repair

import com.example.model.TargetOsType

object RepairHandlerRegistry {
    private val handlers: Map<TargetOsType, OsRepairHandler> = mapOf(
        TargetOsType.WINDOWS to WindowsRepairHandler(),
        TargetOsType.APPLE to AppleMacRepairHandler(),
        TargetOsType.LINUX to LinuxRepairHandler(),
        TargetOsType.IGEL to IgelRepairHandler(),
        TargetOsType.UNKNOWN to UnknownCustomRepairHandler()
    )

    fun getHandler(osType: TargetOsType): OsRepairHandler {
        return handlers[osType] ?: UnknownCustomRepairHandler()
    }

    fun getAllHandlers(): List<OsRepairHandler> {
        return handlers.values.toList()
    }
}
