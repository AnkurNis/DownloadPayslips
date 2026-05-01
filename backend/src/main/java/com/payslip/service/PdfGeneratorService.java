package com.payslip.service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.HorizontalAlignment;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import com.payslip.model.Employee;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import com.itextpdf.kernel.colors.Color;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.Locale;

@Service
public class PdfGeneratorService {

    private static final DeviceRgb NAVY        = new DeviceRgb(0,   32,  96);
    private static final DeviceRgb BLUE_ACCENT = new DeviceRgb(0,   102, 204);
    private static final DeviceRgb GRAY_HEADER = new DeviceRgb(80,  80,  80);
    private static final DeviceRgb GRAY_BORDER = new DeviceRgb(200, 200, 200);
    private static final DeviceRgb GRAY_BG     = new DeviceRgb(245, 245, 245);
    private static final DeviceRgb TOTAL_BG    = new DeviceRgb(235, 235, 235);
    private static final DeviceRgb TEXT_DARK   = new DeviceRgb(30,  30,  30);
    private static final DeviceRgb TEXT_MUTED  = new DeviceRgb(110, 110, 110);

    public byte[] generatePayslip(Employee emp,
                                   String companyName, String companyAddress,
                                   String companyEmail, String companyPhone,
                                   String companyWebsite,
                                   String payMonth, String payYear) throws IOException {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
        Document    doc = new Document(pdf, PageSize.A4);
        doc.setMargins(28, 32, 28, 32);

        PdfFont bold    = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        PdfFont regular = PdfFontFactory.createFont(StandardFonts.HELVETICA);
        PdfFont italic  = PdfFontFactory.createFont(StandardFonts.HELVETICA_OBLIQUE);

        String safeCompany = safe(companyName, "Company Name");
        String period = payMonth + " " + payYear;

        // ── 1. HEADER ─────────────────────────────────────────────────────────
        Table header = fullWidthTable(new float[]{70, 30});
        header.setBackgroundColor(NAVY);

        Cell nameCell = new Cell().setBorder(Border.NO_BORDER)
                .setPadding(14).setVerticalAlignment(VerticalAlignment.MIDDLE);
        nameCell.add(new Paragraph(safeCompany.toUpperCase())
                .setFont(bold).setFontSize(15).setFontColor(ColorConstants.WHITE).setMarginBottom(4));
        nameCell.add(new Paragraph("SALARY SLIP — " + period.toUpperCase())
                .setFont(regular).setFontSize(9).setFontColor(new DeviceRgb(180, 210, 240)));

        Cell logoCell = new Cell().setBorder(Border.NO_BORDER)
                .setPadding(10).setTextAlignment(TextAlignment.RIGHT)
                .setVerticalAlignment(VerticalAlignment.MIDDLE);
        byte[] logoBytes = tryLoad("static/company-logo.jpeg");
        if (logoBytes != null) {
            logoCell.add(new Image(ImageDataFactory.create(logoBytes))
                    .setMaxHeight(52).setMaxWidth(72)
                    .setHorizontalAlignment(HorizontalAlignment.RIGHT));
        }
        header.addCell(nameCell).addCell(logoCell);
        doc.add(header);

        // ── 2. EMPLOYEE DETAILS ───────────────────────────────────────────────
        doc.add(sectionHeading("Employee Details", bold));

        Table info = fullWidthTable(new float[]{22, 28, 22, 28});
        info.setBorder(new SolidBorder(GRAY_BORDER, 0.5f));

        addInfoCell(info, "Name",          safe(emp.getName(), "-"),          bold, regular, false);
        addInfoCell(info, "Employee ID",   safe(emp.getEmpId(), "-"),         bold, regular, false);
        addInfoCell(info, "Designation",   safe(emp.getDesignation(), "-"),   bold, regular, true);
        addInfoCell(info, "Project Name",  safe(emp.getProjectName(), "-"),   bold, regular, true);
        addInfoCell(info, "UAN No.",       safe(emp.getUanNumber(), "-"),     bold, regular, false);
        addInfoCell(info, "ESIC No.",      safe(emp.getEsicNumber(), "-"),    bold, regular, false);
        addInfoCell(info, "Account No.",   safe(emp.getAccountNumber(), "-"), bold, regular, true);
        addInfoCell(info, "IFSC Code",     safe(emp.getIfscCode(), "-"),      bold, regular, true);
        addInfoCell(info, "Working Days",  emp.getWorkingDays() + " Days",    bold, regular, false);
        addInfoCellEmpty(info, bold, regular, false);

        doc.add(info);

        // ── 3. EARNINGS & DEDUCTIONS ──────────────────────────────────────────
        doc.add(new Paragraph(" ").setMarginTop(10));

        Table twoCol = fullWidthTable(new float[]{50, 50});

        // Earnings
        Cell earnWrap = new Cell().setBorder(Border.NO_BORDER).setPaddingRight(6);
        earnWrap.add(sectionHeading("Earnings", bold));
        Table earnTable = amountTable();
        addColHeader(earnTable, "Particulars", "Amount (INR)", bold);
        int ei = 0;
        addAmtRow(earnTable, "Basic Salary",     fmt(emp.getBasicSalary()),     regular, bold, ei++ % 2 == 0);
        addAmtRow(earnTable, "HRA",              fmt(emp.getHra()),             regular, bold, ei++ % 2 == 0);
        addAmtRow(earnTable, "LTA",              fmt(emp.getLta()),             regular, bold, ei++ % 2 == 0);
        addAmtRow(earnTable, "Other Allowances", fmt(emp.getOtherAllowances()), regular, bold, ei++ % 2 == 0);
        addAmtRow(earnTable, "Bonus",            fmt(emp.getBonus()),           regular, bold, ei   % 2 == 0);
        addTotalRow(earnTable, "Total Earnings", fmt(emp.getTotalEarnings()),   bold);
        earnWrap.add(earnTable);

        // Deductions
        Cell dedWrap = new Cell().setBorder(Border.NO_BORDER).setPaddingLeft(6);
        dedWrap.add(sectionHeading("Deductions", bold));
        Table dedTable = amountTable();
        addColHeader(dedTable, "Particulars", "Amount (INR)", bold);
        int di = 0;
        addAmtRow(dedTable, "Provident Fund",   fmt(emp.getProvidentFund()),   regular, bold, di++ % 2 == 0);
        addAmtRow(dedTable, "ESIC",             fmt(emp.getEsic()),            regular, bold, di++ % 2 == 0);
        addAmtRow(dedTable, "TDS",              fmt(emp.getTds()),             regular, bold, di++ % 2 == 0);
        addAmtRow(dedTable, "Professional Tax", fmt(emp.getProfessionalTax()), regular, bold, di++ % 2 == 0);
        addAmtRow(dedTable, "Salary Advance",   fmt(emp.getSalaryAdvance()),   regular, bold, di   % 2 == 0);
        addTotalRow(dedTable, "Total Deductions", fmt(emp.getTotalDeductions()), bold);
        dedWrap.add(dedTable);

        twoCol.addCell(earnWrap).addCell(dedWrap);
        doc.add(twoCol);

        // ── 4. NET PAY BAR ────────────────────────────────────────────────────
        doc.add(new Paragraph(" ").setMarginTop(10));
        Table netBar = fullWidthTable(new float[]{55, 45});
        netBar.setBackgroundColor(BLUE_ACCENT);

        netBar.addCell(new Cell().setBorder(Border.NO_BORDER).setPadding(12));
        Cell netCell = new Cell().setBorder(Border.NO_BORDER).setPadding(12)
                .setTextAlignment(TextAlignment.RIGHT);
        netCell.add(new Paragraph("NET PAYABLE")
                .setFont(bold).setFontSize(9)
                .setFontColor(new DeviceRgb(200, 225, 255)).setMarginBottom(2));
        netCell.add(new Paragraph(fmt(emp.getNetPay()) + "  INR")
                .setFont(bold).setFontSize(16).setFontColor(ColorConstants.WHITE));
        netBar.addCell(netCell);
        doc.add(netBar);

        // ── 5. SIGNATURE + FOOTER ─────────────────────────────────────────────
        doc.add(new Paragraph(" ").setMarginTop(14));
        Table sigRow = fullWidthTable(new float[]{45, 55});

        Cell sigCell = new Cell().setBorder(Border.NO_BORDER);
        byte[] sigBytes = tryLoad("static/authorized-signature.png");
        if (sigBytes != null) {
            sigCell.add(new Image(ImageDataFactory.create(sigBytes))
                    .setMaxHeight(55).setMaxWidth(72));
        }
        sigCell.add(new Paragraph("(Authorized Signatory)")
                .setFont(italic).setFontSize(8).setFontColor(TEXT_MUTED));
        sigCell.add(new Paragraph(safeCompany)
                .setFont(bold).setFontSize(8).setFontColor(TEXT_DARK));
        sigRow.addCell(sigCell);

        Cell addrCell = new Cell().setBorder(Border.NO_BORDER)
                .setTextAlignment(TextAlignment.RIGHT);
        addrCell.add(new Paragraph(safeCompany)
                .setFont(bold).setFontSize(9).setFontColor(TEXT_DARK).setMarginBottom(3));
        if (notBlank(companyAddress)) addrCell.add(new Paragraph(companyAddress)
                .setFont(regular).setFontSize(7.5f).setFontColor(TEXT_MUTED).setMarginBottom(1));
        if (notBlank(companyWebsite)) addrCell.add(new Paragraph("Web: " + companyWebsite)
                .setFont(regular).setFontSize(7.5f).setFontColor(TEXT_MUTED));
        if (notBlank(companyEmail))   addrCell.add(new Paragraph("Email: " + companyEmail)
                .setFont(regular).setFontSize(7.5f).setFontColor(TEXT_MUTED));
        if (notBlank(companyPhone))   addrCell.add(new Paragraph("Phone: " + companyPhone)
                .setFont(regular).setFontSize(7.5f).setFontColor(TEXT_MUTED));
        sigRow.addCell(addrCell);
        doc.add(sigRow);

        doc.add(new Paragraph(
                "This is a system-generated payslip.")
                .setFont(italic).setFontSize(7).setFontColor(TEXT_MUTED)
                .setTextAlignment(TextAlignment.CENTER)
                .setBorderTop(new SolidBorder(GRAY_BORDER, 0.5f))
                .setMarginTop(10).setPaddingTop(6));

        doc.close();
        return baos.toByteArray();
    }

    // ── Layout helpers ────────────────────────────────────────────────────────

    private Paragraph sectionHeading(String text, PdfFont bold) {
        return new Paragraph(text.toUpperCase())
                .setFont(bold).setFontSize(8).setFontColor(GRAY_HEADER)
                .setCharacterSpacing(0.8f)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 1f))
                .setMarginBottom(4).setPaddingBottom(3);
    }

    private Table fullWidthTable(float[] cols) {
        return new Table(UnitValue.createPercentArray(cols))
                .setWidth(UnitValue.createPercentValue(100));
    }

    private void addInfoCell(Table t, String label, String value,
                              PdfFont bold, PdfFont regular, boolean shaded) {
         final Color ROW_SHADED = new DeviceRgb(245, 247, 250);
        Color bg = shaded ? ROW_SHADED : ColorConstants.WHITE;
        t.addCell(new Cell().setBackgroundColor(bg).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.4f))
                .setBorderRight(new SolidBorder(GRAY_BORDER, 0.4f)).setPadding(6)
                .add(new Paragraph(label).setFont(bold).setFontSize(8.5f).setFontColor(TEXT_MUTED)));
        t.addCell(new Cell().setBackgroundColor(bg).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.4f))
                .setBorderRight(new SolidBorder(GRAY_BORDER, 0.4f)).setPadding(6)
                .add(new Paragraph(value).setFont(regular).setFontSize(8.5f).setFontColor(TEXT_DARK)));
    }

    private void addInfoCellEmpty(Table t, PdfFont bold, PdfFont regular, boolean shaded) {
        addInfoCell(t, "", "", bold, regular, shaded);
    }

    private Table amountTable() {
        return new Table(UnitValue.createPercentArray(new float[]{62, 38}))
                .setWidth(UnitValue.createPercentValue(100))
                .setBorder(new SolidBorder(GRAY_BORDER, 0.5f));
    }

    private void addColHeader(Table t, String col1, String col2, PdfFont bold) {
        t.addCell(new Cell().setBackgroundColor(GRAY_BG).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.8f)).setPadding(6)
                .add(new Paragraph(col1).setFont(bold).setFontSize(8.5f).setFontColor(GRAY_HEADER)));
        t.addCell(new Cell().setBackgroundColor(GRAY_BG).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.8f)).setPadding(6)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph(col2).setFont(bold).setFontSize(8.5f).setFontColor(GRAY_HEADER)));
    }

    private void addAmtRow(Table t, String label, String amount,
                            PdfFont regular, PdfFont bold, boolean shaded) {
         final Color ROW_SHADED = new DeviceRgb(245, 247, 250);
        Color bg = shaded ? ROW_SHADED : ColorConstants.WHITE;
        t.addCell(new Cell().setBackgroundColor(bg).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.3f)).setPadding(5)
                .add(new Paragraph(label).setFont(regular).setFontSize(9).setFontColor(TEXT_DARK)));
        t.addCell(new Cell().setBackgroundColor(bg).setBorder(Border.NO_BORDER)
                .setBorderBottom(new SolidBorder(GRAY_BORDER, 0.3f)).setPadding(5)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph(amount).setFont(bold).setFontSize(9).setFontColor(TEXT_DARK)));
    }

    private void addTotalRow(Table t, String label, String amount, PdfFont bold) {
        t.addCell(new Cell().setBackgroundColor(TOTAL_BG).setBorder(Border.NO_BORDER)
                .setBorderTop(new SolidBorder(GRAY_BORDER, 0.8f)).setPadding(6)
                .add(new Paragraph(label).setFont(bold).setFontSize(9).setFontColor(TEXT_DARK)));
        t.addCell(new Cell().setBackgroundColor(TOTAL_BG).setBorder(Border.NO_BORDER)
                .setBorderTop(new SolidBorder(GRAY_BORDER, 0.8f)).setPadding(6)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(new Paragraph(amount).setFont(bold).setFontSize(9).setFontColor(TEXT_DARK)));
    }

    private String fmt(double v) {
        return NumberFormat.getNumberInstance(new Locale("en", "IN")).format(Math.round(v));
    }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private String safe(String s, String fallback) {
        return (s != null && !s.isBlank()) ? s : fallback;
    }

    private byte[] tryLoad(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }
}
