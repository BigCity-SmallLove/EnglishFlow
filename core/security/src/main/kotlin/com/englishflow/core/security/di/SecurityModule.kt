package com.englishflow.core.security.di

import com.englishflow.core.security.AndroidKeystoreAesGcmCipher
import com.englishflow.core.security.EncryptedSecretStorage
import com.englishflow.core.security.SecretCipher
import com.englishflow.core.security.SecretStorage
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {
    @Binds
    @Singleton
    abstract fun bindSecretCipher(impl: AndroidKeystoreAesGcmCipher): SecretCipher

    @Binds
    @Singleton
    abstract fun bindSecretStorage(impl: EncryptedSecretStorage): SecretStorage
}
