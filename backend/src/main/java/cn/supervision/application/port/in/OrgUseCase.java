package cn.supervision.application.port.in;
import cn.supervision.application.command.OrgCommands;
import cn.supervision.application.dto.OrgViews;
import java.util.List;
public interface OrgUseCase {
    List<OrgViews.RegionView> tree(long actorId);
    OrgViews.RegionView createRegion(long actorId, OrgCommands.CreateRegion command);
    OrgViews.AreaView createArea(long actorId, OrgCommands.CreateArea command);
    OrgViews.StoreView createStore(long actorId, OrgCommands.CreateStore command);
    OrgViews.StoreView updateStore(long actorId, long storeId, OrgCommands.UpdateStore command);
    void disableStore(long actorId, long storeId, Integer expectedVersion);
}
