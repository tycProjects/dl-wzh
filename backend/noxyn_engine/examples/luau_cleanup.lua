-- Explicit cleanup for event connections and temporary instances.
local Trove = {}
Trove.__index = Trove
function Trove.new() return setmetatable({items = {}}, Trove) end
function Trove:Add(item) table.insert(self.items, item); return item end
function Trove:Clean()
    for i = #self.items, 1, -1 do
        local item = self.items[i]
        if typeof(item) == "RBXScriptConnection" then item:Disconnect()
        elseif typeof(item) == "Instance" then item:Destroy()
        elseif type(item) == "function" then item() end
        self.items[i] = nil
    end
end
return Trove
