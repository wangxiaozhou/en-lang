package com.example.englishlearningapp;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.SimpleTimeZone;
import java.util.UUID;
import java.util.Arrays;
import android.util.Base64;
import android.util.Log;

public class AccessToken {
    private String accessKeyId;
    private String accessKeySecret;
    private String token;
    private long expireTime;
    
    private final static String TIME_ZONE = "GMT";
    private final static String FORMAT_ISO8601 = "yyyy-MM-dd'T'HH:mm:ss'Z'";
    private final static String URL_ENCODING = "UTF-8";
    private static final String ALGORITHM_NAME = "HmacSHA1";
    private static final String ENCODING = "UTF-8";

    public AccessToken(String accessKeyId, String accessKeySecret) {
        this.accessKeyId = accessKeyId;
        this.accessKeySecret = accessKeySecret;
    }

    public String getToken() {
        return token;
    }

    public long getExpireTime() {
        return expireTime;
    }

    public void apply() throws Exception {
        Log.d("AccessToken", "Applying for access token");
        // 所有请求参数
        Map<String, String> queryParamsMap = new HashMap<String, String>();
        queryParamsMap.put("AccessKeyId", accessKeyId);
        queryParamsMap.put("Action", "CreateToken");
        queryParamsMap.put("Version", "2019-02-28");
        queryParamsMap.put("Timestamp", getISO8601Time(null));
        queryParamsMap.put("Format", "JSON");
        queryParamsMap.put("RegionId", "cn-shanghai");
        queryParamsMap.put("SignatureMethod", "HMAC-SHA1");
        queryParamsMap.put("SignatureVersion", "1.0");
        queryParamsMap.put("SignatureNonce", getUniqueNonce());
        
        // 1.构造规范化的请求字符串
        String queryString = canonicalizedQuery(queryParamsMap);
        if (null == queryString) {
            Log.e("AccessToken", "构造规范化的请求字符串失败！");
            return;
        }
        
        // 2.构造签名字符串
        String method = "GET";  // 发送请求的 HTTP 方法，GET
        String urlPath = "/";   // 请求路径
        String stringToSign = createStringToSign(method, urlPath, queryString);
        if (null == stringToSign) {
            Log.e("AccessToken", "构造签名字符串失败");
            return;
        }
        
        // 3.计算签名
        String signature = sign(stringToSign, accessKeySecret + "&");
        if (null == signature) {
            Log.e("AccessToken", "计算签名失败!");
            return;
        }
        
        // 4.将签名加入到第1步获取的请求字符串
        String queryStringWithSign = "Signature=" + signature + "&" + queryString;
        Log.d("AccessToken", "带有签名的请求字符串：" + queryStringWithSign);
        
        // 5.发送HTTP GET请求，获取token
        processGETRequest(queryStringWithSign);
    }
    
    /**
     * 获取时间戳
     * 必须符合ISO8601规范，并需要使用UTC时间，时区为+0。
     */
    public static String getISO8601Time(Date date) {
        Date nowDate = date;
        if (null == date) {
            nowDate = new Date();
        }
        SimpleDateFormat df = new SimpleDateFormat(FORMAT_ISO8601);
        df.setTimeZone(new SimpleTimeZone(0, TIME_ZONE));
        return df.format(nowDate);
    }
    
    /**
     * 获取UUID
     */
    public static String getUniqueNonce() {
        UUID uuid = UUID.randomUUID();
        return uuid.toString();
    }
    
    /**
     * URL编码
     * 使用UTF-8字符集按照RFC3986规则编码请求参数和参数取值。
     */
    public static String percentEncode(String value) throws Exception {
        return value != null ? URLEncoder.encode(value, URL_ENCODING).replace("+", "%20")
                .replace("*", "%2A").replace("%7E", "~") : null;
    }
    
    /***
     * 将参数排序后，进行规范化设置，组合成请求字符串。
     * @param queryParamsMap   所有请求参数
     * @return 规范化的请求字符串
     */
    public static String canonicalizedQuery(Map<String, String> queryParamsMap) {
        String[] sortedKeys = queryParamsMap.keySet().toArray(new String[] {});
        Arrays.sort(sortedKeys);
        String queryString = null;
        try {
            StringBuilder canonicalizedQueryString = new StringBuilder();
            for (String key : sortedKeys) {
                canonicalizedQueryString.append("&")
                        .append(percentEncode(key)).append("=")
                        .append(percentEncode(queryParamsMap.get(key)));
            }
            queryString = canonicalizedQueryString.toString().substring(1);
            Log.d("AccessToken", "规范化后的请求参数串：" + queryString);
        } catch (Exception e) {
            Log.e("AccessToken", "UTF-8 encoding is not supported.", e);
        }
        return queryString;
    }
    
    /***
     * 构造签名字符串
     * @param method       HTTP请求的方法
     * @param urlPath      HTTP请求的资源路径
     * @param queryString  规范化的请求字符串
     * @return 签名字符串
     */
    public static String createStringToSign(String method, String urlPath, String queryString) {
        String stringToSign = null;
        try {
            StringBuilder strBuilderSign = new StringBuilder();
            strBuilderSign.append(method);
            strBuilderSign.append("&");
            strBuilderSign.append(percentEncode(urlPath));
            strBuilderSign.append("&");
            strBuilderSign.append(percentEncode(queryString));
            stringToSign = strBuilderSign.toString();
            Log.d("AccessToken", "构造的签名字符串：" + stringToSign);
        } catch (Exception e) {
            Log.e("AccessToken", "UTF-8 encoding is not supported.", e);
        }
        return stringToSign;
    }
    
    /***
     * 计算签名
     * @param stringToSign      签名字符串
     * @param accessKeySecret   阿里云AccessKey Secret加上与号&
     * @return 计算得到的签名
     */
    public static String sign(String stringToSign, String accessKeySecret) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance(ALGORITHM_NAME);
            mac.init(new javax.crypto.spec.SecretKeySpec(
                    accessKeySecret.getBytes(ENCODING),
                    ALGORITHM_NAME
            ));
            byte[] signData = mac.doFinal(stringToSign.getBytes(ENCODING));
            String signBase64 = Base64.encodeToString(signData, Base64.NO_WRAP);
            Log.d("AccessToken", "计算的得到的签名：" + signBase64);
            String signUrlEncode = percentEncode(signBase64);
            Log.d("AccessToken", "UrlEncode编码后的签名：" + signUrlEncode);
            return signUrlEncode;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalArgumentException(e.toString());
        } catch (Exception e) {
            throw new IllegalArgumentException(e.toString());
        }
    }
    
    /***
     * 发送HTTP GET请求，获取token和有效期时间戳。
     * @param queryString 请求参数
     */
    public void processGETRequest(String queryString) {
        /**
         * 设置HTTP GET请求
         * 1. 使用HTTPS协议
         * 2. Token服务域名：nls-meta.cn-shanghai.aliyuncs.com
         * 3. 请求路径：/
         * 4. 设置请求参数
         */
        String url = "https://nls-meta.cn-shanghai.aliyuncs.com";
        url = url + "/";
        url = url + "?" + queryString;
        Log.d("AccessToken", "HTTP请求链接：" + url);
        try {
            URL obj = new URL(url);
            HttpURLConnection con = (HttpURLConnection) obj.openConnection();
            con.setRequestMethod("GET");
            con.setRequestProperty("Accept", "application/json");
            
            int responseCode = con.getResponseCode();
            Log.d("AccessToken", "Response Code : " + responseCode);
            
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(con.getInputStream()));
            String inputLine;
            StringBuilder response = new StringBuilder();
            
            while ((inputLine = in.readLine()) != null) {
                response.append(inputLine);
            }
            in.close();
            
            // 解析JSON响应
            Log.d("AccessToken", "Response: " + response.toString());
            org.json.JSONObject jsonObject = new org.json.JSONObject(response.toString());
            if (jsonObject.has("Token")) {
                org.json.JSONObject tokenObject = jsonObject.getJSONObject("Token");
                token = tokenObject.getString("Id");
                expireTime = tokenObject.getLong("ExpireTime");
                Log.d("AccessToken", "Got token: " + token + ", expire time: " + expireTime);
            } else {
                Log.e("AccessToken", "Failed to get token: " + response.toString());
            }
        } catch (Exception e) {
            Log.e("AccessToken", "Error in processGETRequest", e);
        }
    }

    // 检查token是否需要续期
    public boolean needRenew() {
        long currentTime = System.currentTimeMillis() / 1000; // 转换为秒
        long timeUntilExpire = expireTime - currentTime;
        // 当还有一小时过期或者已经过期时，需要续期
        return timeUntilExpire <= 3600; // 3600秒 = 1小时
    }

    // 续期token
    public void renew() throws Exception {
        // 重新申请token
        apply();
    }
}