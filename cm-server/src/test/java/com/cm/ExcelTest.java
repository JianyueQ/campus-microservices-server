package com.cm;

import com.cm.annotation.Excel;
import com.cm.utils.excel.ExcelUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@Slf4j
@SpringBootTest(classes = {CmServerApplication.class})
public class ExcelTest {

    public class TestExcel {
        @Excel(name = "测试")
        private String test;
    }

    @Test
    public void testExcel() {
        log.info("开始测试Excel工具类");
        ExcelUtil<TestExcel> excelUtil = new ExcelUtil<>(TestExcel.class);
        excelUtil.getFields();
    }


}
