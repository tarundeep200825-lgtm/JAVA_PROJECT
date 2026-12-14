package service;

import dao.SkillDAO;
import model.Skill;
import util.FileUtil;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

/** MEMBER A - reads a CSV file (skill_name,category), validates each row and inserts new skills. */
public class SkillImportService {
    private final SkillDAO skillDAO = new SkillDAO();

    /** Returns a one-line summary like "added 3, skipped 1 (already exist), invalid 2". */
    public String importFile(String path) throws IOException, SQLException {
        List<String> lines = FileUtil.readLines(path);        // IOException if the file is missing
        int added = 0, skipped = 0, invalid = 0;

        for (String line : lines) {
            String[] parts = line.split(",", -1);
            if (parts[0].trim().equalsIgnoreCase("skill_name")) continue;        // header row
            if (parts.length != 2 || parts[0].trim().isEmpty() || parts[1].trim().isEmpty()) {
                invalid++;
                continue;
            }
            String name = parts[0].trim();
            if (skillDAO.findByName(name) != null) {
                skipped++;
                continue;
            }
            Skill s = new Skill();
            s.setName(name);
            s.setCategory(parts[1].trim());
            skillDAO.save(s);
            added++;
        }
        ActivityLogger.getInstance().log("CSV_IMPORT file=" + path + " added=" + added);
        return "added " + added + ", skipped " + skipped + " (already exist), invalid " + invalid;
    }
}
