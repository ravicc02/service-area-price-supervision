package cn.supervision.application.command;
public record UploadCommand(String fileName, String contentType, byte[] content) {}
