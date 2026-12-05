package com.huntercodexs.cinegate.invoice.database.converter;

import com.huntercodexs.cinegate.invoice.config.crypto.FieldCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Installs the cipher of {@link EncryptedCpfConverter} with the key of invoice.data-key. An invalid key stops the
 * service at startup (no invoice with a CPF that cannot be read back).
 */
@Component
public class FieldCipherInstaller {

    public FieldCipherInstaller(@Value("${invoice.data-key}") String key) {
        EncryptedCpfConverter.use(new FieldCipher(key));
    }
}
