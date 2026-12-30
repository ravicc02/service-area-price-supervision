package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.Inputs;
import cn.supervision.application.command.OrgCommands;
import cn.supervision.application.dto.OkResponse;
import cn.supervision.application.dto.OrgViews;
import cn.supervision.application.port.in.OrgUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class OrgController {
    private final OrgUseCase org;
    private final CurrentActorResolver actors;

    public OrgController(OrgUseCase org, CurrentActorResolver actors) {
        this.org = org;
        this.actors = actors;
    }

    @GetMapping("/org/tree")
    public List<OrgViews.RegionView> tree(HttpServletRequest req) {
        return org.tree(actors.requireActorId(req));
    }

    @PostMapping("/org/regions")
    public OrgViews.RegionView createRegion(HttpServletRequest req,
                                            @RequestBody Map<String, Object> body) {
        return org.createRegion(actors.requireActorId(req), OrgCommands.CreateRegion.from(body));
    }

    @PostMapping("/org/areas")
    public OrgViews.AreaView createArea(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        return org.createArea(actors.requireActorId(req), OrgCommands.CreateArea.from(body));
    }

    @PostMapping("/org/stores")
    public OrgViews.StoreView createStore(HttpServletRequest req,
                                          @RequestBody Map<String, Object> body) {
        return org.createStore(actors.requireActorId(req), OrgCommands.CreateStore.from(body));
    }

    @PutMapping("/org/stores/{id}")
    public OrgViews.StoreView updateStore(HttpServletRequest req, @PathVariable long id,
                                          @RequestBody Map<String, Object> body) {
        return org.updateStore(actors.requireActorId(req), id, OrgCommands.UpdateStore.from(body));
    }

    @PostMapping("/org/stores/{id}/disable")
    public OkResponse disableStore(HttpServletRequest req, @PathVariable long id,
                                   @RequestBody(required = false) Map<String, Object> body) {
        org.disableStore(actors.requireActorId(req), id, Inputs.intg(body, "version"));
        return OkResponse.of();
    }
}
