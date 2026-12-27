package site.govana.vyzedesk.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.AssetType;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

@Controller
@RequestMapping("/cmdb")
public class CmdbController {

    private final AssetRepository assetRepo;
    private final UserAccountRepository userRepo;

    public CmdbController(AssetRepository assetRepo, UserAccountRepository userRepo) {
        this.assetRepo = assetRepo;
        this.userRepo = userRepo;
    }

    @GetMapping
    public String list(Model model) {
        var assets = assetRepo.findAllByOrderByAssetTypeAscInventoryCodeAsc();
        long downCount = assets.stream().filter(a -> a.getStatus() == AssetStatus.DOWN).count();
        long monitoredCount = assets.stream().filter(Asset::isMonitoringEnabled).count();
        model.addAttribute("assets", assets);
        model.addAttribute("downCount", downCount);
        model.addAttribute("monitoredCount", monitoredCount);
        model.addAttribute("assetTypes", AssetType.values());
        model.addAttribute("users", userRepo.findAll());
        return "cmdb/list";
    }

    @PostMapping("/new")
    public String create(@RequestParam String inventoryCode,
                         @RequestParam String name,
                         @RequestParam AssetType assetType,
                         @RequestParam String ipAddress,
                         @RequestParam(required = false) String cpu,
                         @RequestParam(required = false) Integer ramGb,
                         @RequestParam(required = false) String osName,
                         @RequestParam(required = false) String location,
                         @RequestParam(required = false) Long ownerId,
                         @RequestParam(required = false, defaultValue = "false") boolean monitoringEnabled,
                         @RequestParam(required = false) String monitorUrl,
                         RedirectAttributes ra) {
        String code = inventoryCode != null ? inventoryCode.trim().toUpperCase() : "";
        if (code.isBlank() || name == null || name.isBlank() || ipAddress == null || ipAddress.isBlank()) {
            ra.addFlashAttribute("error", "Укажите инвентарный номер, название и IP-адрес.");
            return "redirect:/cmdb";
        }
        if (assetRepo.findByInventoryCode(code).isPresent()) {
            ra.addFlashAttribute("error", "Актив с инвентарным номером " + code + " уже существует.");
            return "redirect:/cmdb";
        }
        UserAccount owner = ownerId != null ? userRepo.findById(ownerId).orElse(null) : null;
        assetRepo.save(new Asset(code, name.trim(), assetType, ipAddress.trim(), cpu, ramGb, osName,
                location, owner, AssetStatus.UP, monitoringEnabled, monitorUrl));
        ra.addFlashAttribute("success", "Актив " + code + " добавлен в CMDB.");
        return "redirect:/cmdb";
    }
}
