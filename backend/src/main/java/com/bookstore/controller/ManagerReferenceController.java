package com.bookstore.controller;

import com.bookstore.dto.ReferenceForm;
import com.bookstore.service.ManagerReferenceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/manager")
public class ManagerReferenceController {

    private final ManagerReferenceService references;

    public ManagerReferenceController(ManagerReferenceService references) {
        this.references = references;
    }

    @GetMapping("/categories")
    public String categories(Model model) {
        model.addAttribute("categories", references.categories());
        model.addAttribute("parentCategories", references.categories());
        if (!model.containsAttribute("form")) model.addAttribute("form", new ReferenceForm());
        return "manager/categories";
    }

    @GetMapping("/categories/{id}/edit")
    public String editCategory(@PathVariable Long id, Model model) {
        model.addAttribute("categories", references.categories());
        model.addAttribute("parentCategories", references.categories());
        model.addAttribute("form", references.categoryForm(id));
        model.addAttribute("editingId", id);
        return "manager/categories";
    }

    @PostMapping("/categories")
    public String createCategory(@ModelAttribute ReferenceForm form, RedirectAttributes ra) {
        references.saveCategory(null, form);
        ra.addFlashAttribute("success", "Đã thêm thể loại.");
        return "redirect:/manager/categories";
    }

    @PostMapping("/categories/{id}")
    public String updateCategory(@PathVariable Long id, @ModelAttribute ReferenceForm form,
                                 RedirectAttributes ra) {
        references.saveCategory(id, form);
        ra.addFlashAttribute("success", "Đã cập nhật thể loại.");
        return "redirect:/manager/categories";
    }

    @PostMapping("/categories/{id}/delete")
    public String deleteCategory(@PathVariable Long id, RedirectAttributes ra) {
        references.deleteCategory(id);
        ra.addFlashAttribute("success", "Đã xoá thể loại.");
        return "redirect:/manager/categories";
    }

    @GetMapping("/authors")
    public String authors(Model model) {
        model.addAttribute("authors", references.authors());
        if (!model.containsAttribute("form")) model.addAttribute("form", new ReferenceForm());
        return "manager/authors";
    }

    @GetMapping("/authors/{id}/edit")
    public String editAuthor(@PathVariable Long id, Model model) {
        model.addAttribute("authors", references.authors());
        model.addAttribute("form", references.authorForm(id));
        model.addAttribute("editingId", id);
        return "manager/authors";
    }

    @PostMapping("/authors")
    public String createAuthor(@ModelAttribute ReferenceForm form, RedirectAttributes ra) {
        references.saveAuthor(null, form);
        ra.addFlashAttribute("success", "Đã thêm tác giả.");
        return "redirect:/manager/authors";
    }

    @PostMapping("/authors/{id}")
    public String updateAuthor(@PathVariable Long id, @ModelAttribute ReferenceForm form, RedirectAttributes ra) {
        references.saveAuthor(id, form);
        ra.addFlashAttribute("success", "Đã cập nhật tác giả.");
        return "redirect:/manager/authors";
    }

    @PostMapping("/authors/{id}/delete")
    public String deleteAuthor(@PathVariable Long id, RedirectAttributes ra) {
        references.deleteAuthor(id);
        ra.addFlashAttribute("success", "Đã xoá tác giả.");
        return "redirect:/manager/authors";
    }

    @GetMapping("/publishers")
    public String publishers(Model model) {
        model.addAttribute("publishers", references.publishers());
        if (!model.containsAttribute("form")) model.addAttribute("form", new ReferenceForm());
        return "manager/publishers";
    }

    @GetMapping("/publishers/{id}/edit")
    public String editPublisher(@PathVariable Long id, Model model) {
        model.addAttribute("publishers", references.publishers());
        model.addAttribute("form", references.publisherForm(id));
        model.addAttribute("editingId", id);
        return "manager/publishers";
    }

    @PostMapping("/publishers")
    public String createPublisher(@ModelAttribute ReferenceForm form, RedirectAttributes ra) {
        references.savePublisher(null, form);
        ra.addFlashAttribute("success", "Đã thêm nhà xuất bản.");
        return "redirect:/manager/publishers";
    }

    @PostMapping("/publishers/{id}")
    public String updatePublisher(@PathVariable Long id, @ModelAttribute ReferenceForm form, RedirectAttributes ra) {
        references.savePublisher(id, form);
        ra.addFlashAttribute("success", "Đã cập nhật nhà xuất bản.");
        return "redirect:/manager/publishers";
    }

    @PostMapping("/publishers/{id}/delete")
    public String deletePublisher(@PathVariable Long id, RedirectAttributes ra) {
        references.deletePublisher(id);
        ra.addFlashAttribute("success", "Đã xoá nhà xuất bản.");
        return "redirect:/manager/publishers";
    }
}
