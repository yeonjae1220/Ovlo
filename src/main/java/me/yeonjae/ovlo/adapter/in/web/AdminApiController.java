package me.yeonjae.ovlo.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import me.yeonjae.ovlo.adapter.in.web.dto.request.UpdateMemberRoleRequest;
import me.yeonjae.ovlo.application.dto.result.AdminBoardResult;
import me.yeonjae.ovlo.application.dto.result.AdminMemberResult;
import me.yeonjae.ovlo.application.dto.result.AdminPostResult;
import me.yeonjae.ovlo.application.dto.result.AdminStatsResult;
import me.yeonjae.ovlo.application.dto.result.AdminUniversityResult;
import me.yeonjae.ovlo.application.service.admin.AdminService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin", description = "어드민 API (ADMIN role 전용)")
@RestController
@RequestMapping("/api/v1/admin")
public class AdminApiController {

    private final AdminService adminService;

    public AdminApiController(AdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(summary = "전체 회원 목록 조회")
    @GetMapping("/members")
    public ResponseEntity<Page<AdminMemberResult>> getMembers(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminService.getMembers(pageable));
    }

    @Operation(summary = "회원 역할 변경")
    @PatchMapping("/members/{id}/role")
    public ResponseEntity<AdminMemberResult> updateMemberRole(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return ResponseEntity.ok(adminService.updateMemberRole(id, request.role()));
    }

    @Operation(summary = "전체 게시판 목록 조회")
    @GetMapping("/boards")
    public ResponseEntity<Page<AdminBoardResult>> getBoards(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminService.getBoards(pageable));
    }

    @Operation(summary = "전체 게시글 목록 조회")
    @GetMapping("/posts")
    public ResponseEntity<Page<AdminPostResult>> getPosts(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminService.getPosts(pageable));
    }

    @Operation(summary = "전체 대학교 목록 조회")
    @GetMapping("/universities")
    public ResponseEntity<Page<AdminUniversityResult>> getUniversities(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(adminService.getUniversities(pageable));
    }

    @Operation(summary = "전체 통계 조회")
    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResult> getStats() {
        return ResponseEntity.ok(adminService.getStats());
    }
}
