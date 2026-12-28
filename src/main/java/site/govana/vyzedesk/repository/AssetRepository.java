package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.AssetType;
import site.govana.vyzedesk.domain.UserAccount;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, Long> {
    Optional<Asset> findByInventoryCode(String inventoryCode);
    List<Asset> findByOwnerOrderByAssetTypeAsc(UserAccount owner);
    List<Asset> findByMonitoringEnabledTrue();
    long countByMonitoringEnabledTrue();
    long countByMonitoringEnabledTrueAndStatus(AssetStatus status);
    List<Asset> findByMonitoringEnabledTrueAndStatusOrderByInventoryCodeAsc(AssetStatus status);
    List<Asset> findByAssetTypeOrderByInventoryCodeAsc(AssetType assetType);
    List<Asset> findAllByOrderByAssetTypeAscInventoryCodeAsc();
}
