package cn.supervision.application.dto;
/** 过滤器认证通过后的当前账号摘要。 */
public record ActorView(long id, String username, String role, boolean mustChangePassword) {}
