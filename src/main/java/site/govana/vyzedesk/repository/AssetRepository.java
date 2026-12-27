package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetType;
import site.govana.vyzedesk.domain.UserAccount;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, Long> {
    Optional<Asset> findByInventoryCode(String inventoryCode);
    List<Asset> findByOwnerOrderByAssetTypeAsc(UserAccount owner);
    List<Asset> findByMonitoringEnabledTrue();
    List<Asset> findByAssetTypeOrderByInventoryCodeAsc(AssetType assetType);
    List<Asset> findAllByOrderByAssetTypeAscInventoryCodeAsc();
}
