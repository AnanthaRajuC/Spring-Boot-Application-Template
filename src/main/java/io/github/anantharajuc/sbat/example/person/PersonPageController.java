package io.github.anantharajuc.sbat.example.person;

import java.util.List;
import java.util.stream.IntStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import io.github.anantharajuc.sbat.core_backend.api.ResourcePaths;
import lombok.AllArgsConstructor;

/**
 * The person pages of the web UI. They apply the same visibility rules as the API.
 */
@Controller
@RequestMapping(ResourcePaths.SBAT.V1.ROOT)
@AllArgsConstructor
public class PersonPageController
{
	private final PersonService personService;

	@GetMapping(ResourcePaths.SBAT.V1.PERSONS)
	public String persons()
	{
		return "redirect:/sbat/listPersons";
	}

	@GetMapping("/listPersons")
	public String listPersons(Model model, Authentication authentication,
			@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size)
	{
		addPage(model, PersonScope.readableBy(authentication), page, size);

		return "pages/listPersons";
	}

	@GetMapping("/listPersonsByUsers")
	public String listOwnPersons(Model model, Authentication authentication,
			@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size)
	{
		addPage(model, authentication.getName(), page, size);

		return "pages/listPersonsByUsers";
	}

	private void addPage(Model model, String owner, int page, int size)
	{
		Page<PersonResponse> persons = personService.findAll(owner,
				PageRequest.of(Math.max(1, page) - 1, Math.clamp(size, 1, 100), Sort.by("id")));

		List<Integer> pageNumbers = IntStream.rangeClosed(1, persons.getTotalPages()).boxed().toList();

		model.addAttribute("personPage", persons);
		model.addAttribute("pageNumbers", pageNumbers);
	}
}
