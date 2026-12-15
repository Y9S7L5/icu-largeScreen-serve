package com.jiangbei.icu.board.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jiangbei.icu.board.config.BoardProperties;
import com.jiangbei.icu.board.dto.ManualData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 手工录入数据（手术人数、备注、电话、值班医生等）的本地持久化。
 *
 * <p>保存在 board.manual-file 指定的 json 文件中，修改后一直生效。
 */
@Service
public class ManualDataService {

    private static final Logger log = LoggerFactory.getLogger(ManualDataService.class);

    private final ObjectMapper objectMapper;
    private final Path file;
    private volatile ManualData cache;

    public ManualDataService(ObjectMapper objectMapper, BoardProperties properties) {
        this.objectMapper = objectMapper;
        this.file = Paths.get(properties.getManualFile()).toAbsolutePath().normalize();
    }

    public synchronized ManualData get() {
        if (cache != null) {
            return cache;
        }
        ManualData data = loadFromDisk();
        if (data == null) {
            data = new ManualData();
        }
        cache = data;
        return cache;
    }

    public synchronized ManualData save(ManualData data) {
        if (data == null) {
            data = new ManualData();
        }
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), data);
            cache = data;
            log.info("手工录入数据已保存: {}", file);
        } catch (Exception e) {
            throw new IllegalStateException("保存手工录入数据失败: " + file, e);
        }
        return data;
    }

    private ManualData loadFromDisk() {
        File f = file.toFile();
        if (!f.exists()) {
            return null;
        }
        try {
            ManualData data = objectMapper.readValue(f, ManualData.class);
            log.info("已加载手工录入数据: {}", file);
            return data;
        } catch (Exception e) {
            log.warn("读取手工录入数据失败，使用默认值: {}", e.getMessage());
            return null;
        }
    }
}
