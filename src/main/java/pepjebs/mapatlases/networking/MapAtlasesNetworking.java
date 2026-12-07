package pepjebs.mapatlases.networking;

import pepjebs.mapatlases.MapAtlasesMod;

public class MapAtlasesNetworking {

    public static final ChannelHandler CHANNEL = ChannelHandler.builder(MapAtlasesMod.MOD_ID)
            .version(9)
            .register(NetworkDir.PLAY_TO_CLIENT, S2CMapPacketWrapper.class, S2CMapPacketWrapper::new)
            .register(NetworkDir.PLAY_TO_CLIENT, S2CDebugUpdateMapPacket.class, S2CDebugUpdateMapPacket::new)
            .register(NetworkDir.PLAY_TO_CLIENT, S2CDeathPointPacket.class, S2CDeathPointPacket::new)
            .register(NetworkDir.PLAY_TO_CLIENT, S2CBigMapIndexPacket.class, S2CBigMapIndexPacket::new)
            // both dir
            .register(NetworkDir.BOTH, C2S2COpenAtlasScreenPacket.class, C2S2COpenAtlasScreenPacket::new)

            .register(NetworkDir.PLAY_TO_SERVER, C2SSelectSlicePacket.class, C2SSelectSlicePacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRemoveMarkerPacket.class, C2SRemoveMarkerPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2STakeAtlasPacket.class, C2STakeAtlasPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRemoveMapPacket.class, C2SRemoveMapPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SAddWaypointPacket.class, C2SAddWaypointPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRemoveWaypointPacket.class, C2SRemoveWaypointPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SDeathTeleportPacket.class, C2SDeathTeleportPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SWaystoneTeleportPacket.class, C2SWaystoneTeleportPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRequestAtlasWindowPacket.class, C2SRequestAtlasWindowPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRequestMapsPacket.class, C2SRequestMapsPacket::new)
            .register(NetworkDir.PLAY_TO_SERVER, C2SRequestBigMapPacket.class, C2SRequestBigMapPacket::new)


            .build();

    public static void init() {

    }
}
