package cn.supervision.domain.model;
public record Sku(long id, String code, String name, String brand, String spec, Integer packQty,
                  String unit, String category, String barcode, String status, int version) {}
