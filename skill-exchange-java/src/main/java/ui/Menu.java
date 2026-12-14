package ui;

import model.User;

/** Every menu screen implements this, so StudentMenu can keep them in one array (polymorphism). */
public interface Menu {
    void run(User me);
}
