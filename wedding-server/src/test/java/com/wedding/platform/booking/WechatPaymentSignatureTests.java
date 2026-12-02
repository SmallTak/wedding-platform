package com.wedding.platform.booking;
import com.wedding.platform.booking.payment.*;
import com.wedding.platform.platform.web.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class WechatPaymentSignatureTests {
    @TempDir Path temp;
    private final String apiKey="0123456789abcdef0123456789abcdef";
    @Test void acceptsAuthenticatedEncryptedPaymentAndRejectsTamperingReplayAndWrongSerial() throws Exception {
        var keys=keys();var gateway=gateway(keys);
        String transaction="{\"appid\":\"wx-test\",\"mchid\":\"merchant-test\",\"out_trade_no\":\"booking123\",\"transaction_id\":\"tx123\",\"trade_state\":\"SUCCESS\",\"amount\":{\"total\":10000,\"currency\":\"CNY\"},\"payer\":{\"openid\":\"open123\"},\"success_time\":\"2026-10-08T20:00:00+08:00\"}";
        String body=encrypt(transaction);Map<String,String> headers=sign(keys,body,Instant.now().getEpochSecond());
        var parsed=gateway.parsePayment(headers,body);assertEquals(10000,parsed.amountFen());assertEquals("open123",parsed.openId());
        assertThrows(ApiException.class,()->gateway.parsePayment(headers,body+" "));
        assertThrows(ApiException.class,()->gateway.parsePayment(signUnchecked(keys,body,Instant.now().minusSeconds(301).getEpochSecond()),body));
        var wrong=new HashMap<>(headers);wrong.put("wechatpay-serial","WRONG");assertThrows(ApiException.class,()->gateway.parsePayment(wrong,body));
        assertThrows(ApiException.class,()->gateway.parsePayment(Map.of(),body));
    }
    @Test void verifiesRefundMerchantAndMoneyFromEncryptedPayload() throws Exception {
        var keys=keys();var gateway=gateway(keys);
        String refund="{\"mchid\":\"merchant-test\",\"out_trade_no\":\"booking123\",\"out_refund_no\":\"refund123\",\"refund_status\":\"SUCCESS\",\"amount\":{\"total\":10000,\"refund\":10000,\"currency\":\"CNY\"}}";
        String body=encrypt(refund);var parsed=gateway.parseRefund(sign(keys,body,Instant.now().getEpochSecond()),body);
        assertEquals("merchant-test",parsed.merchantId());assertEquals("refund123",parsed.refundNo());assertEquals(10000,parsed.amountFen());assertEquals("CNY",parsed.currency());
    }
    @Test void missingProductionCredentialsNeverFallsBackToFakePayment() {
        var gateway=new WechatPaymentGateway(new WechatProperties());assertFalse(gateway.ready());
        assertThrows(ApiException.class,()->gateway.prepay("booking123","预约",10000,"openid",Instant.now().plusSeconds(1800)));
    }
    private KeyPair keys() throws Exception {var generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);return generator.generateKeyPair();}
    private WechatPaymentGateway gateway(KeyPair pair) throws Exception {
        Path privateFile=temp.resolve("private.pem"),publicFile=temp.resolve("public.pem");
        Files.writeString(privateFile,pem("PRIVATE KEY",pair.getPrivate().getEncoded()));Files.writeString(publicFile,pem("PUBLIC KEY",pair.getPublic().getEncoded()));
        var p=new WechatProperties();p.setPayEnabled(true);p.setAppId("wx-test");p.setMerchantId("merchant-test");p.setMerchantSerialNumber("test-serial");
        p.setPrivateKeyPath(privateFile.toString());p.setPublicKeyPath(publicFile.toString());p.setPublicKeyId("PUB_KEY_ID_TEST");p.setApiV3Key(apiKey);p.setNotifyBaseUrl("https://example.invalid");
        return new WechatPaymentGateway(p);
    }
    private String pem(String name,byte[] bytes) {return "-----BEGIN "+name+"-----\n"+Base64.getMimeEncoder(64,new byte[]{'\n'}).encodeToString(bytes)+"\n-----END "+name+"-----\n";}
    private String encrypt(String payload) throws Exception {
        String nonce="123456789012",associated="transaction";Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(apiKey.getBytes(StandardCharsets.UTF_8),"AES"),new GCMParameterSpec(128,nonce.getBytes(StandardCharsets.UTF_8)));
        cipher.updateAAD(associated.getBytes(StandardCharsets.UTF_8));String encrypted=Base64.getEncoder().encodeToString(cipher.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        return "{\"id\":\"event123\",\"create_time\":\"2026-10-08T20:00:00+08:00\",\"resource_type\":\"encrypt-resource\",\"event_type\":\"TRANSACTION.SUCCESS\",\"resource\":{\"algorithm\":\"AEAD_AES_256_GCM\",\"ciphertext\":\""+encrypted+"\",\"nonce\":\""+nonce+"\",\"associated_data\":\""+associated+"\",\"original_type\":\"transaction\"}}";
    }
    private Map<String,String> sign(KeyPair keys,String body,long timestamp) throws Exception {
        var signature=Signature.getInstance("SHA256withRSA");signature.initSign(keys.getPrivate());signature.update((timestamp+"\nnonce\n"+body+"\n").getBytes(StandardCharsets.UTF_8));
        return Map.of("wechatpay-serial","PUB_KEY_ID_TEST","wechatpay-timestamp",String.valueOf(timestamp),"wechatpay-nonce","nonce","wechatpay-signature",Base64.getEncoder().encodeToString(signature.sign()));
    }
    private Map<String,String> signUnchecked(KeyPair keys,String body,long timestamp) {try{return sign(keys,body,timestamp);}catch(Exception e){throw new RuntimeException(e);}}
}
