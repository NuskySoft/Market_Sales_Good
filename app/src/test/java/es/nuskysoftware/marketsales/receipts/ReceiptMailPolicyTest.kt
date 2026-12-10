package es.nuskysoftware.marketsales.receipts

import org.junit.Assert.*
import org.junit.Test

/** Regresión del alcance de email y vinculación de las solicitudes al proveedor. */
class ReceiptMailPolicyTest {
    @Test fun onlyOAuthProvidersAreSupported(){
        assertTrue(ReceiptMailPolicy.supported("gmail_oauth"))
        assertTrue(ReceiptMailPolicy.supported("outlook"))
        for(provider in listOf("smtp","gmail","","unknown"))assertFalse(ReceiptMailPolicy.supported(provider))
    }

    @Test fun senderAndProviderMustBothMatch(){
        val sender="shop@example.com"
        assertTrue(ReceiptMailPolicy.matches("gmail_oauth",sender,"gmail_oauth","SHOP@example.com"))
        assertTrue(ReceiptMailPolicy.matches("outlook",sender,"outlook",sender))
        assertFalse(ReceiptMailPolicy.matches("smtp",sender,"smtp",sender))
        assertFalse(ReceiptMailPolicy.matches("",sender,"gmail_oauth",sender))
        assertFalse(ReceiptMailPolicy.matches("gmail_oauth",sender,"outlook",sender))
        assertFalse(ReceiptMailPolicy.matches("outlook",sender,"outlook","other@example.com"))
        assertFalse(ReceiptMailPolicy.matches("outlook","","outlook",""))
    }
}
