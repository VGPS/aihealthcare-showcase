package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.infrastructure.ingestion.web.VendorPageBackfillService;
import com.wgblackmon.aihealthcare.infrastructure.scheduler.PipelineAsyncRunner;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * Admin "Run Now" trigger for the vendor page history archive backfill (VC-1 pilot).
 *
 * <p>Starts {@link VendorPageBackfillService#run()} in the background and returns 202 at once;
 * the per-page result is written to the application log and the pipeline run history under the
 * id {@code vendor-page-backfill}. Under {@code /admin/**}, so ADMIN only. Deliberately manual,
 * with no scheduler: the run makes slow, paced requests to the Internet Archive.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Slf4j
@Controller
@RequestMapping("/admin/pipelines/vendor-page-backfill")
public class VendorPageBackfillController {

    private final VendorPageBackfillService backfillService;
    private final PipelineAsyncRunner asyncRunner;

    public VendorPageBackfillController(VendorPageBackfillService backfillService,
                                        PipelineAsyncRunner asyncRunner) {
        log.debug("VendorPageBackfillController() | backfillService={}, asyncRunner={}",
                  backfillService.getClass().getSimpleName(), asyncRunner.getClass().getSimpleName());
        this.backfillService = backfillService;
        this.asyncRunner = asyncRunner;
    }

    @PostMapping
    @ResponseBody
    public ResponseEntity<Map<String, Object>> run() {
        log.debug("run()");
        return asyncRunner.runAsync("vendor-page-backfill", backfillService::run);
    }
}
