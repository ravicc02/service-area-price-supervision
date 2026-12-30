package cn.supervision.application.observation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标记登录/登出入口，由 config/observation 切面记录到 login_logs。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface TrackLogin {
    Action action() default Action.LOGIN;
    enum Action { LOGIN, LOGOUT }
}
