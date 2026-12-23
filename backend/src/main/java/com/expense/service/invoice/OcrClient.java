package com.expense.service.invoice;

import com.expense.dto.invoice.OcrEngineResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/** OCR 服务 HTTP 客户端（FastAPI，默认 127.0.0.1:8001） */
@Component
public class OcrClient {

    @Value("${expense.ocr.base-url:http://127.0.0.1:8001}")
    private String baseUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OcrEngineResult recognize(byte[] bytes, String filename) {
        try {
            String boundary = "----ExpenseOcr" + UUID.randomUUID().toString().replace("-", "");
            String safeName = (filename == null ? "invoice" : filename).replace("\"", "'");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"file\"; filename=\"" + safeName + "\"\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

            String url = baseUrl.endsWith("/") ? baseUrl + "ocr" : baseUrl + "/ocr";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("OCR 服务返回状态码 " + response.statusCode());
            }
            return objectMapper.readValue(response.body(), OcrEngineResult.class);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("OCR 调用被中断", e);
        } catch (java.net.http.HttpConnectTimeoutException e) {
            throw new IllegalStateException("连接 OCR 服务超时（" + baseUrl + "），请确认 OCR 服务已启动", e);
        } catch (java.net.http.HttpTimeoutException e) {
            throw new IllegalStateException("OCR 识别超时（60 秒），请稍后重试", e);
        } catch (java.net.ConnectException e) {
            throw new IllegalStateException("无法连接 OCR 服务（" + baseUrl + "），请确认 OCR 服务已启动", e);
        } catch (java.io.IOException e) {
            String msg = e.getMessage();
            throw new IllegalStateException("OCR 服务连接异常："
                    + (msg == null || msg.isBlank() ? e.getClass().getSimpleName() : msg), e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new IllegalStateException("OCR 服务调用失败："
                    + (msg == null || msg.isBlank() ? e.getClass().getSimpleName() : msg), e);
        }
    }
}
