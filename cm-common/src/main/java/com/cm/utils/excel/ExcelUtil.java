package com.cm.utils.excel;

import com.cm.annotation.Excel;
import com.cm.annotation.Excel.Type;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Excel相关处理
 *
 * @author 31373
 */
@Slf4j
public class ExcelUtil<T> {

    /**
     * 实体对象类型
     */
    private Class<T> clazz;
    /**
     * 数据列表
     */
    private List<T> list;
    /**
     * 导出数据类型
     */
    private Type type;
    /**
     * 工作表的名称
     */
    private String sheetName;
    /**
     * 标题
     */
    private String title;
    /**
     * 工作簿对象
     */
    private Workbook wb;
    /**
     * 工作表对象
     */
    private Sheet sheet;
    /**
     * 样式列表
     */
    private List<CellStyle> styles;
    /**
     * 字段列表
     */
    private List<Object[]> fields;
    /**
     * 当前行号
     */
    private int rownum;
    /**
     * 对象的子列表方法
     */
    private Method subMethod;
    /**
     * 对象的子列表属性
     */
    private List<Field> subFields;
    /**
     * 行高
     */
    private short rowHeight;

    // 构造函数
    public ExcelUtil(Class<T> clazz) {
        this.clazz = clazz;
    }

    /**
     * 获取所有定义的字段
     */
    private void createExcelField() {
        //获取字段注解信息
        this.fields = getFields();
        //根据注解中的sort排序字段
        this.fields = this.fields.stream().sorted(Comparator.comparing(objects -> ((Excel) objects[1]).sort())).collect(Collectors.toList());
        //获取行高
        this.rowHeight = getRowHeight();
    }

    /**
     * 根据注解获取最大行高
     *
     * @return 行高
     */
    public short getRowHeight() {
        double maxHeight = 0;
        for (Object[] field : this.fields) {
            Excel excel = (Excel) field[1];
            maxHeight = Math.max(excel.height(), maxHeight);
        }
        return (short) (maxHeight * 20);
    }

    /**
     * 获取字段注解信息
     */
    public List<Object[]> getFields() {
        List<Object[]> fields = new ArrayList<>();
        List<Field> tempFields = new ArrayList<>();
        //获取当前类的父类中声明的所有字段
        tempFields.addAll(Arrays.asList(clazz.getSuperclass().getDeclaredFields()));
        //获取当前类中声明的所有字段
        tempFields.addAll(Arrays.asList(clazz.getDeclaredFields()));
        //遍历字段,添加字段信息
        for (Field field : tempFields) {
            addField(fields, field);
        }
        return fields;
    }

    /**
     * 添加字段信息
     *
     * @param field  字段
     * @param fields 字段信息
     */
    public void addField(List<Object[]> fields, Field field) {
        //单注解
        if (field.isAnnotationPresent(Excel.class)) {
            Excel excelAnnotation = field.getAnnotation(Excel.class);
            if (excelAnnotation != null && (excelAnnotation.type() == Type.ALL || excelAnnotation.type() == type)) {
                //将字段注解信息和字段添加到fields列表中
                fields.add(new Object[]{field, excelAnnotation});
            }
            //判断字段是否为集合类型
            if (Collection.class.isAssignableFrom(field.getType())) {
                subMethod = getSubMethod(field.getName(), clazz);
                //获取字段的参数化类型，例如对于List<Student>类型的字段,这里获取到的是List<Student>这个完整类型信息
                ParameterizedType parameterizedType = (ParameterizedType) field.getGenericType();
                //获取泛型的实际类型参数，例如对于List<Student>，这里获取到的就是Student.class
                Class<?> subClass = (Class<?>) parameterizedType.getActualTypeArguments()[0];
                /**
                 * 获取泛型类型（如Student类）中所有带有@Excel注解的字段，以便后续处理嵌套对象的属性
                 * 这样做的原因是为了处理复杂的对象结构。例如，如果有一个字段是List<OrderItem>类型，
                 * 而OrderItem类中又有多个带有@Excel注解的字段，那么在导出Excel时，需要知道OrderItem类中的具体字段信息，
                 * 以便正确地将嵌套对象的属性映射到Excel的列中。
                 */
                this.subFields = FieldUtils.getFieldsListWithAnnotation(subClass, Excel.class);
            }
        }
    }

    /**
     * 获取子列表方法
     *
     * @param name  字段名
     * @param clazz 类
     * @return 子列表方法
     */
    public Method getSubMethod(String name, Class<T> clazz) {
        StringBuilder getMethodName = new StringBuilder("get");
        getMethodName.append(name.substring(0, 1).toUpperCase());
        getMethodName.append(name.substring(1));
        Method method = null;
        try {
            method = clazz.getMethod(getMethodName.toString(), new Class[]{});
        } catch (Exception e) {
            log.error("获取对象异常{}", e.getMessage());
        }
        return method;
    }
}
