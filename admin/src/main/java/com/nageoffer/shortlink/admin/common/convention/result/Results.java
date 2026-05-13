

package com.nageoffer.shortlink.admin.common.convention.result;

import com.nageoffer.shortlink.admin.common.convention.errorcode.BaseErrorCode;
import com.nageoffer.shortlink.admin.common.convention.exception.AbstractException;

import java.util.Optional;

/**
 * 统一返回对象构造工具。
 *
 * <p>Controller 不直接 new Result，而是通过这个工具类创建成功或失败响应。
 * 这样返回结构、成功码、默认错误码都集中在一个地方维护。</p>
 */
public final class Results {

    /**
     * 构造不携带 data 的成功响应。
     */
    public static Result<Void> success() {
        return new Result<Void>()
                .setCode(Result.SUCCESS_CODE);
    }

    /**
     * 构造携带 data 的成功响应。
     */
    public static <T> Result<T> success(T data) {
        return new Result<T>()
                .setCode(Result.SUCCESS_CODE)
                .setData(data);
    }

    /**
     * 构建默认服务端失败响应。
     *
     * <p>未识别异常会落到这个兜底错误码。</p>
     */
    public static Result<Void> failure() {
        return new Result<Void>()
                .setCode(BaseErrorCode.SERVICE_ERROR.code())
                .setMessage(BaseErrorCode.SERVICE_ERROR.message());
    }

    /**
     * 通过业务异常构建失败响应。
     *
     * <p>项目内主动抛出的 ClientException、ServiceException 等都会继承 AbstractException，
     * 从而把明确的错误码和错误消息返回给前端。</p>
     */
    public static Result<Void> failure(AbstractException abstractException) {
        String errorCode = Optional.ofNullable(abstractException.getErrorCode())
                .orElse(BaseErrorCode.SERVICE_ERROR.code());
        String errorMessage = Optional.ofNullable(abstractException.getErrorMessage())
                .orElse(BaseErrorCode.SERVICE_ERROR.message());
        return new Result<Void>()
                .setCode(errorCode)
                .setMessage(errorMessage);
    }

    /**
     * 通过 errorCode、errorMessage 构建失败响应。
     */
    public static Result<Void> failure(String errorCode, String errorMessage) {
        return new Result<Void>()
                .setCode(errorCode)
                .setMessage(errorMessage);
    }
}
