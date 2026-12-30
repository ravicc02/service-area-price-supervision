package cn.supervision.domain.port;

import cn.supervision.domain.model.PriceRule;
import cn.supervision.domain.model.RuleProjection;
import cn.supervision.domain.model.Sku;
import cn.supervision.domain.model.SupervisionEntry;
import cn.supervision.domain.model.SupervisionProjection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CatalogRepository {
    List<Sku> skus(String keyword);
    Optional<Sku> skuById(long id);
    Optional<Sku> skuByCode(String code);
    Optional<Sku> skuByBarcode(String barcode, Long excludeId);
    long insertSku(String code, String name, String brand, String spec, Integer packQty,
                   String unit, String category, String barcode, String status);
    int updateSku(long id, String name, String brand, String spec, Integer packQty, String unit,
                  String category, String barcode, String status, int expectedVersion);
    long countSkuBusinessRefs(long skuId);

    List<SupervisionProjection> supervisionOfStores(Collection<Long> storeIds);
    Optional<SupervisionEntry> supervisionById(long id);
    List<SupervisionEntry> supervisionOfStoreSku(long storeId, long skuId);
    boolean hasOpenSupervision(long storeId, long skuId);
    long insertSupervision(long storeId, long skuId, LocalDate validFrom, LocalDate validTo);
    int stopSupervision(long id, LocalDate stopDate, int expectedVersion);

    List<RuleProjection> rules(Collection<Long> regionIds, Long skuId);
    Optional<RuleProjection> ruleProjectionById(long id);
    List<PriceRule> publishedRules(long regionId, long skuId);
    Optional<PriceRule> effectiveRule(long regionId, long skuId, LocalDateTime at);
    long insertRule(PriceRule rule);
}
