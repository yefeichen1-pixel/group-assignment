package com.hsp.common.util;

import com.alibaba.excel.EasyExcel;
import com.hsp.common.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Excel 导入导出工具（基于 EasyExcel）
 */
public final class ExcelUtil {

    private ExcelUtil() {
    }

    /** 设置浏览器下载响应头 */
    public static void setDownloadHeader(HttpServletResponse response, String fileName) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + encoded + ".xlsx");
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
    }

    /** 固定表头导出 */
    public static <T> void export(HttpServletResponse response, String fileName, String sheetName,
                                  Class<T> head, List<T> data) throws IOException {
        setDownloadHeader(response, fileName);
        EasyExcel.write(response.getOutputStream(), head).sheet(sheetName).doWrite(data);
    }

    /** 动态表头导出（如各科成绩） */
    public static void exportDynamic(HttpServletResponse response, String fileName, String sheetName,
                                     List<List<String>> head, List<List<Object>> data) throws IOException {
        setDownloadHeader(response, fileName);
        EasyExcel.write(response.getOutputStream()).head(head).sheet(sheetName).doWrite(data);
    }

    /** 同步读取 Excel 全部数据行 */
    public static <T> List<T> read(MultipartFile file, Class<T> clazz) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.param("请选择要上传的文件");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".xlsx")) {
            throw BusinessException.param("仅支持 .xlsx 格式的文件");
        }
        try (InputStream in = file.getInputStream()) {
            List<T> rows = EasyExcel.read(in).head(clazz).sheet().doReadSync();
            return rows == null ? new ArrayList<>() : rows;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("Excel 文件解析失败，请使用系统提供的模板");
        }
    }
}
