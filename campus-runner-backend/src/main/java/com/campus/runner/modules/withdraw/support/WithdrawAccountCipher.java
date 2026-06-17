package com.campus.runner.modules.withdraw.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 提现收款账号 AES-GCM 加密组件。
 *
 * 特点：
 * 1. AES-GCM 同时提供加密和完整性校验；
 * 2. 每次加密使用随机 IV；
 * 3. 数据库存储 Base64(IV + 密文)；
 * 4. 密钥不能硬编码到 Git 仓库。
 */
@Component
public class WithdrawAccountCipher {

    private static final String ALGORITHM =
            "AES/GCM/NoPadding";

    private static final int IV_LENGTH = 12;

    private static final int TAG_LENGTH_BITS = 128;

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final byte[] keyBytes;

    public WithdrawAccountCipher(
            @Value("${campus-runner.withdraw.account-encryption-key:}")
            String base64Key) {

        if (!StringUtils.hasText(base64Key)) {
            this.keyBytes = null;
            return;
        }

        try {
            byte[] decoded = Base64.getDecoder()
                    .decode(base64Key.trim());

            if (decoded.length != 16
                    && decoded.length != 24
                    && decoded.length != 32) {

                throw new IllegalArgumentException(
                        "AES密钥长度必须为16、24或32字节"
                );
            }

            this.keyBytes = decoded;
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "提现账号加密密钥配置不合法",
                    exception
            );
        }
    }

    /**
     * 加密收款账号。
     */
    public String encrypt(String plainText) {

        if (!StringUtils.hasText(plainText)) {
            return null;
        }

        if (keyBytes == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现账号加密密钥未配置"
            );
        }

        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher =
                    Cipher.getInstance(ALGORITHM);

            SecretKeySpec key =
                    new SecretKeySpec(keyBytes, "AES");

            GCMParameterSpec specification =
                    new GCMParameterSpec(
                            TAG_LENGTH_BITS,
                            iv
                    );

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    key,
                    specification
            );

            byte[] cipherText =
                    cipher.doFinal(
                            plainText.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            byte[] result =
                    new byte[iv.length + cipherText.length];

            System.arraycopy(
                    iv,
                    0,
                    result,
                    0,
                    iv.length
            );

            System.arraycopy(
                    cipherText,
                    0,
                    result,
                    iv.length,
                    cipherText.length
            );

            return Base64.getEncoder()
                    .encodeToString(result);

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现账号加密失败"
            );
        }
    }
}