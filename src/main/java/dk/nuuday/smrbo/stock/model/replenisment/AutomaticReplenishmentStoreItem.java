package dk.nuuday.smrbo.stock.model.replenisment;

public interface AutomaticReplenishmentStoreItem {
    String getItemNumber();
    Long getDistributionKeyId();
    int getDefaultMinimumStock();
    Integer getHighUsageMinimumStock();
    Integer getMediumUsageMinimumStock();
    Integer getLowUsageMinimumStock();

    boolean getDefaultAutomaticAdjustment();
    Boolean getHighUsageAutomaticAdjustment();
    Boolean getMediumUsageAutomaticAdjustment();
    Boolean getLowUsageAutomaticAdjustment();

    Integer getStoreId();
    Integer getMinimumStock();
    Boolean getAutomaticAdjustment();
    Integer getAverageWeeklyUsage();

    UsageCategory getUsageCategory();
}
