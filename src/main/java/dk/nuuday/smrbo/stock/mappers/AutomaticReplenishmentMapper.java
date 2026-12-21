package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.stock.entities.AutomaticReplenishment;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdate;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface AutomaticReplenishmentMapper {
    @Mapping(target = "distributionKey", ignore = true)
    @Mapping(target = "stores", ignore = true)
    AutomaticReplenishmentDetails toAutomaticReplenishmentDetails(AutomaticReplenishment automaticReplenishment);

    @Mapping(target = "storeName", ignore = true)
    @Mapping(target = "dailyMinimumStock", ignore = true)
    AutomaticReplenishmentStoreDetails toAutomaticReplenishmentDetails(AutomaticReplenishmentStore automaticReplenishment);

    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "itemNumber", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "stores", ignore = true)
    void updateAutomaticReplenishment(@MappingTarget AutomaticReplenishment automaticReplenishmentDetails, AutomaticReplenishmentUpdate automaticReplenishment);

    @Mapping(target = "usageCategory", ignore = true)
    @Mapping(target = "averageWeeklyUsage", ignore = true)
    @Mapping(target = "updatedBy", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "automaticReplenishment", ignore = true)
    void toAutomaticReplenishmentStore(@MappingTarget AutomaticReplenishmentStore store, AutomaticReplenishmentStoreUpdate storeUpdate);
}
