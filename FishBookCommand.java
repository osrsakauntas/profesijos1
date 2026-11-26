package com.server.professions.command;

import com.server.professions.ProfessionPlugin;
import lombok.RequiredArgsConstructor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@RequiredArgsConstructor
public class FishBookCommand implements CommandExecutor {
    private final ProfessionPlugin plugin;

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessageUtil().format("&cŠią komandą gali naudoti tik žaidėjas."));
            return true;
        }
        plugin.getProfessionGui().openFishBook(player);
        return true;
    }
}