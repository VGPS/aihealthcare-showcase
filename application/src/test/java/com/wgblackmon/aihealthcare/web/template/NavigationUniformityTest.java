package com.wgblackmon.aihealthcare.web.template;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards uniform navigation: every page shows the same member menu to signed-in users.
 *
 * <p>Reads the Thymeleaf templates from the source tree. Each page template must include the
 * member menu ({@code fragments/nav}) or the public menu ({@code fragments/public-nav}, which itself
 * delegates to the member menu for signed-in users), unless it is a sign-in or one-off flow page
 * listed in {@link #NO_MENU_BY_DESIGN}. Every link on the public menu must also exist on the member
 * menu, and no page may hand-build its own menu bar.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-02
 * @updated 2027-01-02
 */
class NavigationUniformityTest {

    private static final Path TEMPLATES = Path.of("application/src/main/resources/templates");

    /** Pages that deliberately show no menu: sign-in flows, the landing page and path chooser. */
    private static final Set<String> NO_MENU_BY_DESIGN = Set.of(
            "login.html", "register.html", "forgot-password.html", "reset-password.html",
            "unsubscribe.html", "follow-result.html", "choose-path.html", "home.html");

    private static final Pattern MENU_INCLUDE = Pattern.compile("fragments/(public-nav|nav)[ ]*::");
    private static final Pattern HREF = Pattern.compile("th:href=[\"]@[{](/[^}?]*)[}][\"]");

    private List<Path> pageTemplates() throws IOException {
        try (Stream<Path> walk = Files.walk(TEMPLATES)) {
            return walk.filter(p -> p.toString().endsWith(".html"))
                       .filter(p -> !p.toString().replace(File.separatorChar, '/').contains("/fragments/"))
                       .toList();
        }
    }

    @Test
    void everyPageShowsAMenu_unlessListedAsNoMenuByDesign() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Path page : pageTemplates()) {
            String name = TEMPLATES.relativize(page).toString().replace(File.separatorChar, '/');
            String content = Files.readString(page);
            if (!MENU_INCLUDE.matcher(content).find() && !NO_MENU_BY_DESIGN.contains(name)) {
                missing.add(name);
            }
        }
        assertThat(missing).as("pages with no menu include").isEmpty();
    }

    @Test
    void noPageBuildsItsOwnMenuBar() throws IOException {
        List<String> handBuilt = new ArrayList<>();
        for (Path page : pageTemplates()) {
            if (Files.readString(page).contains("class=\"nav-bar\"")) {
                handBuilt.add(TEMPLATES.relativize(page).toString());
            }
        }
        assertThat(handBuilt).as("pages with a hand-built menu bar").isEmpty();
    }

    @Test
    void publicMenuDelegatesToMemberMenuForSignedInUsers() throws IOException {
        String publicNav = Files.readString(TEMPLATES.resolve("fragments/public-nav.html"));
        assertThat(publicNav).contains("fragments/nav :: nav(${activePage})");
        assertThat(publicNav).contains("sec:authorize=\"isAuthenticated()\"");
    }

    @Test
    void everyPublicMenuLinkIsAlsoOnTheMemberMenu() throws IOException {
        String publicNav = Files.readString(TEMPLATES.resolve("fragments/public-nav.html"));
        String memberNav = Files.readString(TEMPLATES.resolve("fragments/nav.html"));
        // Sign-in and the logged-in-only links are not part of the comparison.
        Set<String> skip = Set.of("/login", "/logout", "/dashboard");
        List<String> absent = new ArrayList<>();
        Matcher m = HREF.matcher(publicNav);
        while (m.find()) {
            String href = m.group(1);
            if (!skip.contains(href) && !memberNav.contains("@{" + href + "}")) {
                absent.add(href);
            }
        }
        assertThat(absent).as("public menu links missing from the member menu").isEmpty();
    }
}
