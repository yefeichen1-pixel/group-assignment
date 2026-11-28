package com.hsp.system.service;

import com.hsp.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 文件类型与密码加密测试 */
class FileServiceTest {

    private final FileService fileService = new FileService(new com.hsp.config.AppProperties());

    @Test
    void allowedAndDisallowedExtensionsShouldBeDistinguished() {
        assertTrue(FileService.isAllowedExtension("jpg"));
        assertTrue(FileService.isAllowedExtension(".PDF"));
        assertTrue(FileService.isAllowedExtension("docx"));
        assertTrue(FileService.isAllowedExtension("mp3"));
        assertFalse(FileService.isAllowedExtension("exe"));
        assertFalse(FileService.isAllowedExtension("bat"));
        assertFalse(FileService.isAllowedExtension(""));
        assertFalse(FileService.isAllowedExtension(null));
    }

    @Test
    void fileNameShouldBeStrippedToBaseName() {
        assertEquals("作业.txt", FileService.baseName("../../etc/作业.txt"));
        assertEquals("作业.txt", FileService.baseName("C:\\Users\\test\\作业.txt"));
        assertEquals("a.docx", FileService.baseName("a.docx"));
    }

    @Test
    void bcryptShouldHashDifferentlyAndStillMatch() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String hash = encoder.encode("123456");
        assertNotEquals("123456", hash);
        assertTrue(encoder.matches("123456", hash));
        assertFalse(encoder.matches("654321", hash));
    }

    @Test
    void businessExceptionShouldCarryCode() {
        BusinessException ex = BusinessException.forbidden("无权限");
        assertEquals(403, ex.getCode());
        assertEquals("无权限", ex.getMessage());
        assertThrows(BusinessException.class, () -> { throw BusinessException.notFound("不存在"); });
    }
}
