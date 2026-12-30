package cn.supervision.application.dto;
/** 登录用例结果：控制器据此签发 JWT（token 不进应用层）。 */
public record LoginResult(long userId, String username, String role, int tokenVersion, UserView user) {}
