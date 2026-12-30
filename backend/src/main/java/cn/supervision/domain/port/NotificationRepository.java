package cn.supervision.domain.port;

import cn.supervision.domain.model.Notification;
import java.util.List;

public interface NotificationRepository {
    void insert(long userId, String title, String content, Long ticketId);
    List<Notification> listByUser(long userId, int limit);
    int markRead(long id, long userId);
    List<Long> enabledUserIdsOfStore(long storeId);
    List<Long> enabledRegulatorIds(long regionId);
    /** 门店首个启用账号（派发默认责任人）。 */
    java.util.Optional<Long> firstEnabledUserOfStore(long storeId);
    java.util.Optional<String> displayNameOf(long userId);
}
