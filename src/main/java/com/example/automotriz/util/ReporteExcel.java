package com.example.automotriz.util;

import com.example.automotriz.service.ReporteService.Indicador;
import com.example.automotriz.service.ReporteService.ReporteDatos;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public final class ReporteExcel {
    private ReporteExcel() {}

    public static byte[] generar(ReporteDatos d) throws IOException {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet(d.hoja());

            Font fuente = libro.createFont();
            fuente.setBold(true);
            CellStyle negrita = libro.createCellStyle();
            negrita.setFont(fuente);

            Row titulo = hoja.createRow(0);
            titulo.createCell(0).setCellValue("2G AUTOMOTRIZ");
            titulo.createCell(1).setCellValue(d.titulo());
            titulo.getCell(0).setCellStyle(negrita);
            titulo.getCell(1).setCellStyle(negrita);

            int fila = 2;
            for (Indicador i : d.indicadores()) {
                Row r = hoja.createRow(fila++);
                r.createCell(0).setCellValue(i.etiqueta());
                r.createCell(1).setCellValue(i.valor());
            }
            if (!d.indicadores().isEmpty()) fila++;

            Row cabecera = hoja.createRow(fila++);
            for (int i = 0; i < d.encabezados().length; i++) {
                Cell c = cabecera.createCell(i);
                c.setCellValue(d.encabezados()[i]);
                c.setCellStyle(negrita);
            }

            for (Object[] datos : d.filas()) {
                Row r = hoja.createRow(fila++);
                for (int i = 0; i < datos.length; i++) {
                    Object valor = datos[i];
                    if (valor instanceof Number n) {
                        r.createCell(i).setCellValue(n.doubleValue());
                    } else {
                        r.createCell(i).setCellValue(valor == null ? "" : String.valueOf(valor));
                    }
                }
            }

            for (int i = 0; i < d.encabezados().length; i++) hoja.autoSizeColumn(i);

            libro.write(salida);
            return salida.toByteArray();
        }
    }
}
