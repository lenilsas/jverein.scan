package de.meinplugin.scanner;

public class ScannerDevice {

    private final String name;
    private final String driver;

    public ScannerDevice(String name, String driver) {
        this.name = name;
        this.driver = driver;
    }

    public String getName() {
        return name;
    }

    public String getDriver() {
        return driver;
    }

    @Override
    public String toString() {
        return name + " [" + driver + "]";
    }

    @Override
    public int hashCode() {
        return (driver + "\n" + name).toLowerCase().hashCode();
    }

    @Override
    public boolean equals(Object obj) {

        if (!(obj instanceof ScannerDevice)) {
            return false;
        }

        ScannerDevice other = (ScannerDevice) obj;

        return driver.equalsIgnoreCase(other.driver)
                && name.equalsIgnoreCase(other.name);
    }
}

