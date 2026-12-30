package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.CatalogCommands;
import cn.supervision.application.dto.RuleView;
import cn.supervision.application.dto.SkuView;
import cn.supervision.application.dto.StopSupervisionResponse;
import cn.supervision.application.dto.SupervisionView;
import cn.supervision.application.port.in.CatalogUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogUseCase catalog;
    private final CurrentActorResolver actors;

    public CatalogController(CatalogUseCase catalog, CurrentActorResolver actors) {
        this.catalog = catalog;
        this.actors = actors;
    }

    @GetMapping("/skus")
    public List<SkuView> skus(HttpServletRequest req,
                              @RequestParam(required = false) String keyword) {
        return catalog.skus(actors.requireActorId(req), keyword);
    }

    @PostMapping("/skus")
    public SkuView createSku(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        return catalog.createSku(actors.requireActorId(req), CatalogCommands.CreateSku.from(body));
    }

    @PutMapping("/skus/{id}")
    public SkuView updateSku(HttpServletRequest req, @PathVariable long id,
                             @RequestBody Map<String, Object> body) {
        return catalog.updateSku(actors.requireActorId(req), id, CatalogCommands.UpdateSku.from(body));
    }

    @GetMapping("/supervision-list")
    public List<SupervisionView> supervisionList(HttpServletRequest req,
                                                 @RequestParam(required = false) Long storeId) {
        return catalog.supervisionList(actors.requireActorId(req), storeId);
    }

    @PostMapping("/supervision-list")
    public SupervisionView createSupervision(HttpServletRequest req,
                                             @RequestBody Map<String, Object> body) {
        return catalog.createSupervision(actors.requireActorId(req),
            CatalogCommands.CreateSupervision.from(body));
    }

    @PostMapping("/supervision-list/{id}/stop")
    public StopSupervisionResponse stopSupervision(HttpServletRequest req, @PathVariable long id,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        return catalog.stopSupervision(actors.requireActorId(req), id,
            CatalogCommands.StopSupervision.from(body));
    }

    @GetMapping("/rules")
    public List<RuleView> rules(HttpServletRequest req,
                                @RequestParam(required = false) Long regionId,
                                @RequestParam(required = false) Long skuId) {
        return catalog.rules(actors.requireActorId(req), regionId, skuId);
    }

    @PostMapping("/rules")
    public RuleView createRule(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        return catalog.publishRule(actors.requireActorId(req), CatalogCommands.PublishRule.from(body));
    }
}
