package cn.supervision.domain.port;

public interface SchemaRepository {
    /** 幂等建表 + 补列（MySQL 与 H2 MySQL 模式均可重复执行）。 */
    void applySchema();
}
