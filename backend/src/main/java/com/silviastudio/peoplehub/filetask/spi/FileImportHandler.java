package com.silviastudio.peoplehub.filetask.spi;

import java.util.List;

/**
 * 业务模块异步导入 SPI：各模块实现此接口即可接入通用 FileTaskEngine。
 */
public interface FileImportHandler {
    String module();
    String label();
    byte[] buildTemplate();
    /** 处理单行数据，校验或入库失败时抛出异常（message 将写入 file_task_error）。 */
    void importRow(int rowNo, List<String> cells) throws Exception;
}
