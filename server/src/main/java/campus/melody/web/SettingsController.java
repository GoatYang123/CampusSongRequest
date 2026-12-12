package campus.melody.web;

import campus.melody.repository.SettingsRepository;
import campus.melody.repository.SongRepository;
import campus.melody.service.StudentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsRepository settings;
    private final SongRepository songs;
    private final StudentService students;

    public SettingsController(SettingsRepository settings, SongRepository songs, StudentService students) {
        this.settings = settings;
        this.songs = songs;
        this.students = students;
    }

    @GetMapping("/public")
    public Map<String, Object> publicSettings() {
        var current = settings.get();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("siteName", current.siteName());
        result.put("siteDescription", current.siteDescription());
        result.put("announcement", current.announcement());
        result.put("rules", current.rules());
        result.put("requestsOpen", current.requestsOpen());
        result.put("votesOpen", current.votesOpen());
        result.put("pendingCount", songs.countApproved(false));
        result.put("playedCount", songs.countApproved(true));
        result.put("studentCount", students.count());
        return ApiResponse.ok(result);
    }
}
