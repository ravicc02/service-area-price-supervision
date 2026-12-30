package cn.supervision.domain.model;
public record Store(long id, long areaId, String code, String name, String direction,
                    String manager, String status, int version) {}
