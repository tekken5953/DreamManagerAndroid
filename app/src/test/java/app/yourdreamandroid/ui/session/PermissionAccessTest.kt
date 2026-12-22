package app.yourdreamandroid.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionAccessTest {
    @Test
    fun firstRequestAndDenialOfferTheAppropriateAction() {
        assertEquals(PermissionAccess.Request, PermissionAccess.from(false, false, false))
        assertEquals(PermissionAccess.Retry, PermissionAccess.from(false, true, true))
        assertEquals(PermissionAccess.Settings, PermissionAccess.from(false, false, true))
    }

    @Test
    fun grantedPermissionTakesPrecedenceOverRequestHistory() {
        assertEquals(PermissionAccess.Granted, PermissionAccess.from(true, false, true))
    }
}
