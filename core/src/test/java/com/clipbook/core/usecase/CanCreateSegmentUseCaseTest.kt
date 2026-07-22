package com.clipbook.core.usecase

import com.clipbook.core.model.Entitlement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanCreateSegmentUseCaseTest {
    private val useCase = CanCreateSegmentUseCase()

    @Test
    fun freeUserCanCreateSegmentBelowLimit() {
        val result = useCase(Entitlement.Free, currentSavedSegmentCount = 19)

        assertEquals(CreateSegmentAccess.Allowed, result)
    }

    @Test
    fun freeUserCannotCreateSegmentAtLimit() {
        val result = useCase(Entitlement.Free, currentSavedSegmentCount = 20)

        assertTrue(result is CreateSegmentAccess.BlockedByFreeLimit)
    }

    @Test
    fun proUserCanCreateSegmentAboveFreeLimit() {
        val result = useCase(Entitlement.Pro, currentSavedSegmentCount = 100)

        assertEquals(CreateSegmentAccess.Allowed, result)
    }

    @Test
    fun unknownEntitlementUsesFreeLimitForNewSegments() {
        val result = useCase(Entitlement.Unknown, currentSavedSegmentCount = 20)

        assertTrue(result is CreateSegmentAccess.BlockedByFreeLimit)
    }

    @Test
    fun pendingEntitlementUsesFreeLimitForNewSegments() {
        val result = useCase(Entitlement.Pending, currentSavedSegmentCount = 20)

        assertTrue(result is CreateSegmentAccess.BlockedByFreeLimit)
    }
}
