

package com.nageoffer.shortlink.admin.common.convention.result;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 统一接口返回对象。
 *
 * <p>后端接口统一返回 {@code code/message/data/requestId}，前端就不需要为不同接口写不同的解析逻辑。
 * 这是企业项目中非常常见的 API 约定。</p>
 *
 * @param <T> data 的真实类型
 */
@Data
@Accessors(chain = true)
public class Result<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 5679018624309023727L;

    /**
     * 正确返回码
     */
    public static final String SUCCESS_CODE = "0";

    /**
     * 返回码
     */
    private String code;

    /**
     * 返回消息
     */
    private String message;

    /**
     * 响应数据
     */
    private T data;

    /**
     * 请求ID
     */
    private String requestId;

    /**
     * 判断当前响应是否为业务成功。
     *
     * <p>这里判断的是业务 code，不是 HTTP 状态码。项目里很多异常也会返回 HTTP 200，
     * 但 code 不是 0，前端要按 code 判断业务是否成功。</p>
     */
    public boolean isSuccess() {
        return SUCCESS_CODE.equals(code);
    }
}
