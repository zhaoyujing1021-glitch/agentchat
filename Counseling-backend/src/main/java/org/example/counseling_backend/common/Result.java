package org.example.counseling_backend.common;

import lombok.Data;

@Data
public class Result<T> {
  private String code;
  private String msg;
  private T data;

  public static <T> Result<T> ok() {
    Result<T> result = new Result<>();
    result.setCode(ResultCode.SUCCESS.getCode());
    result.setMsg(ResultCode.SUCCESS.getMsg());
    return result;
  }

  public static <T> Result<T> ok(T data) {
    Result<T> result = ok();
    result.setData(data);
    return result;
  }

  public static <T> Result<T> error() {
    return error(ResultCode.ERROR);
  }

  public static <T> Result<T> error(ResultCode resultCode) {
    Result<T> result = new Result<>();
    result.setCode(resultCode.getCode());
    result.setMsg(resultCode.getMsg());
    return result;
  }

  public static <T> Result<T> error(String code, String msg) {
    Result<T> result = new Result<>();
    result.setCode(code);
    result.setMsg(msg);
    return result;
  }

  public static <T> Result<T> error(String code, String msg, T data) {
    Result<T> result = error(code, msg);
    result.setData(data);
    return result;
  }
}