package cn.supervision.application.port.in;
import cn.supervision.application.command.CatalogCommands;
import cn.supervision.application.dto.RuleView;
import cn.supervision.application.dto.SkuView;
import cn.supervision.application.dto.StopSupervisionResponse;
import cn.supervision.application.dto.SupervisionView;
import java.util.List;
public interface CatalogUseCase {
    List<SkuView> skus(long actorId, String keyword);
    SkuView createSku(long actorId, CatalogCommands.CreateSku command);
    SkuView updateSku(long actorId, long skuId, CatalogCommands.UpdateSku command);
    List<SupervisionView> supervisionList(long actorId, Long storeId);
    SupervisionView createSupervision(long actorId, CatalogCommands.CreateSupervision command);
    StopSupervisionResponse stopSupervision(long actorId, long id, CatalogCommands.StopSupervision command);
    List<RuleView> rules(long actorId, Long regionId, Long skuId);
    RuleView publishRule(long actorId, CatalogCommands.PublishRule command);
}
