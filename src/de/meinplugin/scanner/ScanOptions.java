package de.meinplugin.scanner;

public class ScanOptions {

    public enum Source {
        GLASS,
        FEEDER,
        DUPLEX
    }

    public enum BitDepth {
        COLOR,
        GRAY,
        BW
    }

    private int dpi = 300;

    private Source source = Source.FEEDER;

    private BitDepth bitDepth = BitDepth.COLOR;

    private String pageSize = "a4";

    private boolean deskew = true;

    private boolean ocr = true;

    private String ocrLanguage = "deu";

    public int getDpi() {
        return dpi;
    }

    public void setDpi(int dpi) {
        this.dpi = dpi;
    }

    public Source getSource() {
        return source;
    }

    public void setSource(Source source) {
        this.source = source;
    }

    public BitDepth getBitDepth() {
        return bitDepth;
    }

    public void setBitDepth(BitDepth bitDepth) {
        this.bitDepth = bitDepth;
    }

    public String getPageSize() {
        return pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }

    public boolean isDeskew() {
        return deskew;
    }

    public void setDeskew(boolean deskew) {
        this.deskew = deskew;
    }

    public boolean isOcr() {
        return ocr;
    }

    public void setOcr(boolean ocr) {
        this.ocr = ocr;
    }

    public String getOcrLanguage() {
        return ocrLanguage;
    }

    public void setOcrLanguage(String ocrLanguage) {
        this.ocrLanguage = ocrLanguage;
    }
}

