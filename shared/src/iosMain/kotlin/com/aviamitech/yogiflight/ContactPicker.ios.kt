package com.aviamitech.yogiflight

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import platform.Contacts.CNContactFamilyNameKey
import platform.Contacts.CNContactGivenNameKey
import platform.Contacts.CNContactPhoneNumbersKey
import platform.Contacts.CNContactProperty
import platform.Contacts.CNPhoneNumber
import platform.ContactsUI.CNContactPickerDelegateProtocol
import platform.ContactsUI.CNContactPickerViewController
import platform.darwin.NSObject

/**
 * Receives the phone number the user taps in iPhone's contact chooser.
 * Written on Windows, where iPhone code cannot be compiled: first build and test this on a Mac.
 */
private class ContactPickerDelegate(private val onPicked: (PickedContact?) -> Unit) :
    NSObject(), CNContactPickerDelegateProtocol {

    override fun contactPicker(picker: CNContactPickerViewController, didSelectContactProperty: CNContactProperty) {
        val contact = didSelectContactProperty.contact
        val number = (didSelectContactProperty.value as? CNPhoneNumber)?.stringValue
        // Reading a detail the chooser did not hand over would crash, so each is checked first.
        val name = listOf(
            if (contact.isKeyAvailable(CNContactGivenNameKey)) contact.givenName else "",
            if (contact.isKeyAvailable(CNContactFamilyNameKey)) contact.familyName else "",
        ).filter { it.isNotBlank() }.joinToString(" ")
        onPicked(if (number.isNullOrBlank()) null else PickedContact(name, number))
    }
}

@Composable
actual fun rememberContactPicker(onPicked: (PickedContact?) -> Unit): () -> Boolean {
    val viewController = LocalUIViewController.current
    val latest by rememberUpdatedState(onPicked)
    // iPhone does not keep the delegate alive itself, so it is held here.
    val delegate = remember { ContactPickerDelegate { latest(it) } }
    return remember(viewController) {
        {
            val picker = CNContactPickerViewController()
            picker.delegate = delegate
            // Showing only phone numbers makes the user choose which number, not just which person.
            picker.displayedPropertyKeys = listOf(CNContactPhoneNumbersKey)
            viewController.presentViewController(picker, animated = true, completion = null)
            true
        }
    }
}
