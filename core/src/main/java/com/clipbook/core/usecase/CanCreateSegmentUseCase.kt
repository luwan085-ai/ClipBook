package com.clipbook.core.usecase

import com.clipbook.core.model.Entitlement

class CanCreateSegmentUseCase {
    operator fun invoke(
        entitlement: Entitlement,
        currentSavedSegmentCount: Int,
    ): CreateSegmentAccess {
        return when {
            entitlement == Entitlement.Pro -> CreateSegmentAccess.Allowed
            currentSavedSegmentCount < FREE_SEGMENT_LIMIT -> CreateSegmentAccess.Allowed
            else -> CreateSegmentAccess.BlockedByFreeLimit(FREE_SEGMENT_LIMIT)
        }
    }

    companion object {
        const val FREE_SEGMENT_LIMIT = 20
    }
}

sealed interface CreateSegmentAccess {
    data object Allowed : CreateSegmentAccess
    data class BlockedByFreeLimit(val limit: Int) : CreateSegmentAccess
}
