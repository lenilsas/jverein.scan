package org.openjverein.plugin.scan;

import java.util.Objects;

public class ScannerDevice
{
  private final String id;

  private final String name;

  private final String driver;

  private final boolean supportsFlatbed;

  private final boolean supportsFeeder;

  private final boolean supportsDuplex;

  private final boolean supportsColor;

  private final boolean supportsGrayscale;

  private final boolean supportsBlackAndWhite;

  public ScannerDevice(String id, String name, String driver,
      boolean supportsFlatbed, boolean supportsFeeder, boolean supportsDuplex,
      boolean supportsColor, boolean supportsGrayscale,
      boolean supportsBlackAndWhite)
  {
    this.id = id;
    this.name = name;
    this.driver = driver;

    this.supportsFlatbed = supportsFlatbed;
    this.supportsFeeder = supportsFeeder;
    this.supportsDuplex = supportsDuplex;

    this.supportsColor = supportsColor;
    this.supportsGrayscale = supportsGrayscale;
    this.supportsBlackAndWhite = supportsBlackAndWhite;
  }

  public String getId()
  {
    return id;
  }

  public String getName()
  {
    return name;
  }

  public String getDriver()
  {
    return driver;
  }

  public boolean supportsFlatbed()
  {
    return supportsFlatbed;
  }

  public boolean supportsFeeder()
  {
    return supportsFeeder;
  }

  public boolean supportsDuplex()
  {
    return supportsDuplex;
  }

  public boolean supportsColor()
  {
    return supportsColor;
  }

  public boolean supportsGrayscale()
  {
    return supportsGrayscale;
  }

  public boolean supportsBlackAndWhite()
  {
    return supportsBlackAndWhite;
  }

  @Override
  public String toString()
  {
    return name;
  }

  @Override
  public boolean equals(Object obj)
  {

    if (this == obj)
    {
      return true;
    }

    if (!(obj instanceof ScannerDevice))
    {
      return false;
    }

    ScannerDevice other = (ScannerDevice) obj;

    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode()
  {
    return Objects.hash(id);
  }

}
