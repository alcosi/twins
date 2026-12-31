package org.twins.core.config;

import org.jasypt.encryption.pbe.StandardPBEStringEncryptor;
import org.jasypt.iv.RandomIvGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;

@Configuration
public class EncryptionConfig {
    private static final String DEFAULT_FEATURER_PARAM_CRYPT_ALGORITHM = "PBEWithHMACSHA512AndAES_256";

    private static StandardPBEStringEncryptor encryptor;
    private static String featurerParamCryptAlgorithm;
    private static String featurerParamCryptPassword;

    @Value("${twin.field.password.key}")
    private String secretKey;

    @Value("${twin.field.password.algorithm:PBEWithHMACSHA512AndAES_256}")
    private String cryptoAlgorithm;

    @Bean
    public StandardPBEStringEncryptor secretEncryptor() {
        StandardPBEStringEncryptor encryptor = new StandardPBEStringEncryptor();
        encryptor.setPassword(secretKey);
        encryptor.setAlgorithm(cryptoAlgorithm);
        encryptor.setIvGenerator(new RandomIvGenerator());
        return encryptor;
    }

    public static StandardPBEStringEncryptor getEncryptor() {
        if (encryptor != null) return encryptor;
        encryptor = new StandardPBEStringEncryptor();
        encryptor.setPassword(featurerParamCryptPassword);
        encryptor.setAlgorithm(featurerParamCryptAlgorithm != null ? featurerParamCryptAlgorithm : DEFAULT_FEATURER_PARAM_CRYPT_ALGORITHM);
        encryptor.setIvGenerator(new RandomIvGenerator());
        return encryptor;
    }

    @Value("${featurer.param.encrypt.key}")
    public void setKey(String key) {
        if (EncryptionConfig.featurerParamCryptPassword != null) return;
        EncryptionConfig.featurerParamCryptPassword = key;
    }

    @Value("${featurer.param.encrypt.algorithm:" + DEFAULT_FEATURER_PARAM_CRYPT_ALGORITHM + "}")
    public void setAlgorithm(String algorithm) {
        if (EncryptionConfig.featurerParamCryptAlgorithm != null) return;
        EncryptionConfig.featurerParamCryptAlgorithm = algorithm;
    }


    @EventListener
    private void initializeConfigurableStaticFields(ContextRefreshedEvent event) {
    }
}
