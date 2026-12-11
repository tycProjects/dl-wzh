-- Server-authoritative RemoteEvent validation pattern (illustrative).
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local Players = game:GetService("Players")
local PurchaseRequest = ReplicatedStorage.Remotes:WaitForChild("PurchaseRequest")
local catalog = require(script.Parent.Catalog)
local lastRequestAt: {[Player]: number} = {}
local COOLDOWN = 0.5

PurchaseRequest.OnServerEvent:Connect(function(player: Player, itemId: unknown)
    if typeof(itemId) ~= "string" or #itemId > 64 then return end
    local now = os.clock()
    if now - (lastRequestAt[player] or 0) < COOLDOWN then return end
    lastRequestAt[player] = now

    local item = catalog[itemId]
    if not item then return end
    local stats = player:FindFirstChild("leaderstats")
    local coins = stats and stats:FindFirstChild("Coins")
    if not coins or not coins:IsA("IntValue") then return end
    if coins.Value < item.price then return end

    -- Re-check all game-specific requirements on the server before committing.
    coins.Value -= item.price
    -- Grant through a server-owned inventory service with duplicate protection.
end)

Players.PlayerRemoving:Connect(function(player)
    lastRequestAt[player] = nil
end)
