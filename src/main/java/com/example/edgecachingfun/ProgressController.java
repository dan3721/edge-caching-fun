package com.example.edgecachingfun;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;

@RestController
@RequestMapping("/api/progress")
public class ProgressController {

    private static final Logger log = LoggerFactory.getLogger(ProgressController.class);

    private final ProgressService progressService;

    public ProgressController(ProgressService progressService) {
        this.progressService = progressService;
    }

    @GetMapping
    public ResponseEntity<ProgressState> getProgress(ServletWebRequest request) {
        ProgressState state = progressService.getState();
        log.info("GET /api/progress called: running={}, percent={}", state.isRunning(), state.getPercentComplete());
        String etag = buildEtag(state);
        if (request.checkNotModified(Objects.requireNonNull(etag))) {
            log.info("GET /api/progress not modified (etag match): {}", etag);
            return null;
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(10, TimeUnit.SECONDS).cachePublic().mustRevalidate())
                .eTag(etag)
                .body(state);
    }

    @GetMapping("/start")
    public ResponseEntity<ProgressState> start() {
        ProgressState state = progressService.start();
        log.info("GET /api/progress/start called: running={}, percent={}", state.isRunning(), state.getPercentComplete());
        return noStore(state);
    }

    @GetMapping("/stop")
    public ResponseEntity<ProgressState> stop() {
        ProgressState state = progressService.stop();
        log.info("GET /api/progress/stop called: running={}, percent={}", state.isRunning(), state.getPercentComplete());
        return noStore(state);
    }

    @GetMapping("/reset")
    public ResponseEntity<ProgressState> reset() {
        ProgressState state = progressService.reset();
        log.info("GET /api/progress/reset called: running={}, percent={}", state.isRunning(), state.getPercentComplete());
        return noStore(state);
    }

    private ResponseEntity<ProgressState> noStore(ProgressState state) {
        String etag = buildEtag(state);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .eTag(etag)
                .body(state);
    }

    private String buildEtag(ProgressState state) {
        return "\"" + state.getPercentComplete() + "-" + state.isRunning() + "-" + state.getLastUpdatedTimestamp() + "\"";
    }
}
