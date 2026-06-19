package com.example.shixiseng.controller;

import com.example.shixiseng.entity.Internship;
import com.example.shixiseng.repository.InternshipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/internships")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class InternshipController {

    private final InternshipRepository internshipRepository;

    @GetMapping
    public ResponseEntity<Page<Internship>> getAllInternships(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(internshipRepository.findAll(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Internship> getInternshipById(@PathVariable String id) {
        Optional<Internship> internship = internshipRepository.findById(id);
        return internship.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/city/{city}")
    public ResponseEntity<Page<Internship>> getInternshipsByCity(
            @PathVariable String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(internshipRepository.findByCity(city, pageable));
    }

    @GetMapping("/company/{companyName}")
    public ResponseEntity<List<Internship>> getInternshipsByCompany(
            @PathVariable String companyName) {
        return ResponseEntity.ok(internshipRepository.findByCompanyName(companyName));
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<Page<Internship>> getInternshipsByCategory(
            @PathVariable String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(internshipRepository.findByCategory(category, pageable));
    }

    @PostMapping
    public ResponseEntity<Internship> createInternship(@RequestBody Internship internship) {
        return ResponseEntity.ok(internshipRepository.save(internship));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteInternship(@PathVariable String id) {
        internshipRepository.deleteById(id);
        return ResponseEntity.ok().build();
    }
}
