package cn.supervision.application.dto;
import java.util.List;
public record PageView<T>(List<T> items, int total) {}
