package com.promanage.infrastructure.interceptor;

import java.io.Serializable;

/**
 * 幂等回放的缓存响应快照（M0-07）。
 * <p>
 * 捕获首次请求的状态码、Content-Type 与响应体字节数组，供重复请求原样回放。
 * </p>
 *
 * @param status     HTTP 状态码
 * @param contentType Content-Type 头值（如 application/json）
 * @param body       响应体字节（不可为 null）
 * @author ProManage Team
 * @since M0-07
 */
public record CachedResponse(int status, String contentType, byte[] body) implements Serializable {

    public CachedResponse {
        if (body == null) {
            body = new byte[0];
        }
    }
}
