package com.jayy.world_splitter.connectivity.positional_overrides;

    public enum PositionalOverrideType
    {
        LEAF(new LeavesPositionalOverride()),
        VINE(new VinePositionalOverride()),
        NONE(new PositionalOverride.DefaultPositionalOverride());


        private PositionalOverride override;
        private PositionalOverrideType(PositionalOverride o)
        {
            override = o;
        }
        public PositionalOverride getOverride()
        {
            return override;
        }
    }
