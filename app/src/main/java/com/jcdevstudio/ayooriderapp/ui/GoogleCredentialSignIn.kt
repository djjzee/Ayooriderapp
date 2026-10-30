package com.jcdevstudio.ayooriderapp.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.jcdevstudio.ayooriderapp.BuildConfig

internal suspend fun ayooGoogleIdToken(context: Context): String {
    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_OAUTH_WEB_CLIENT_ID)
        .build()
    val result = try { CredentialManager.create(context).getCredential(
        context, GetCredentialRequest.Builder().addCredentialOption(option).build()
    ) } catch (e: NoCredentialException) {
        throw IllegalStateException("Google sign-in is unavailable. Try again and check that Google Play services is up to date.", e)
    }
    val credential = result.credential
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        throw IllegalStateException("Select a Google account to continue.")
    }
    return GoogleIdTokenCredential.createFrom(credential.data).idToken
}
