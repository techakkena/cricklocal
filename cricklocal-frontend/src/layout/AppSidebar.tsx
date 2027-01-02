import { usePermissions } from "../context/PermissionContext";
import { useCallback, useEffect, useRef, useState } from "react";
import { useAuth } from "../context/AuthContext";
import { Link, useLocation } from "react-router";

// Assume these icons are imported from an icon library
import {
  GroupIcon,
  CalenderIcon,
  ChevronDownIcon,
  GridIcon,
  HorizontaLDots,
  BoltIcon,
  FileIcon,
  PieChartIcon,
  TimeIcon,
  BoxIcon,
} from "../icons";
import { useSidebar } from "../context/SidebarContext";
import SidebarWidget from "./SidebarWidget";

type NavItem = {
  name: string;
  icon: React.ReactNode;
  path?: string;
  subItems?: { name: string; path: string; pro?: boolean; new?: boolean }[];
};

const navItems: NavItem[] = [
  {
    icon: <GridIcon />,
    name: "Dashboard",
    path: "/",
  },
  {
    icon: <GroupIcon />,
    name: "Manage",
    subItems: [
      { name: "Teams", path: "/teams" },
      { name: "Player Distribution", path: "/player-distribution", new: true },
      { name: "Players", path: "/players" },
      { name: "Global Player Directory", path: "/global-players" },
      { name: "Local Players",path: "/local-players" },
      { name: "Player Registrations", path: "/player-registrations" },
      { name: "Series", path: "/series" },
      { name: "Matches", path: "/matches" },
      { name: "Admin User Management", path: "/admin/users" },
    ],
  },
  {
    icon: <CalenderIcon />,
    name: "Match Center",
    subItems: [
      { name: "Upcoming", path: "/matches/upcoming" },
      { name: "Live", path: "/matches/live" },
      { name: "Performance Points", path: "/matches/performance-points" },
    ],
  },
  {
    icon: <BoltIcon />,
    name: "Live Scoring",
    path: "/live-scoring",
  },
  {
    icon: <FileIcon />,
    name: "Scorecards",
    path: "/scorecards",
  },
];

const othersItems: NavItem[] = [
  {
    icon: <PieChartIcon />,
    name: "Statistics",
    subItems: [
      { name: "Batting", path: "/statistics/batting" },
      { name: "Bowling", path: "/statistics/bowling" },
      { name: "Fielding", path: "/statistics/fielding" },
      { name: "Leaderboards", path: "/statistics/leaderboards" },
    ],
  },
  {
    icon: <TimeIcon />,
    name: "History",
    subItems: [
      { name: "Matches", path: "/history/matches" },
      { name: "Players", path: "/history/players" },
      { name: "Teams", path: "/history/teams" },
    ],
  },
  {
    icon: <BoxIcon />,
    name: "Account Profile",
    path: "/profile",
  },
];

const playerNavItems: NavItem[] = [
  {
    icon: <GridIcon />,
    name: "My Cricket",
    path: "/",
  },
  {
    icon: <GroupIcon />,
    name: "My Profile",
    path: "/profile",
  },
  {
    icon: <GroupIcon />,
    name: "My Teams",
    path: "/teams",
  },
  {
    icon: <GroupIcon />,
    name: "Players",
    path: "/players",
  },
  {
    icon: <CalenderIcon />,
    name: "Series",
    path: "/series",
  },
  {
    icon: <CalenderIcon />,
    name: "Matches",
    path: "/matches",
  },
  {
    icon: <CalenderIcon />,
    name: "Match Center",
    subItems: [
      { name: "Upcoming", path: "/matches/upcoming" },
      { name: "Live", path: "/matches/live" },
      { name: "Performance Points", path: "/matches/performance-points" },
    ],
  },
  {
    icon: <BoltIcon />,
    name: "Live Match Details",
    path: "/live-scoring",
  },
  {
    icon: <FileIcon />,
    name: "Scorecards",
    path: "/scorecards",
  },
  {
    icon: <PieChartIcon />,
    name: "Statistics",
    subItems: [
      { name: "Batting", path: "/statistics/batting" },
      { name: "Bowling", path: "/statistics/bowling" },
      { name: "Fielding", path: "/statistics/fielding" },
      { name: "Leaderboards", path: "/statistics/leaderboards" },
    ],
  },
  {
    icon: <TimeIcon />,
    name: "History",
    subItems: [
      { name: "Matches", path: "/history/matches" },
      { name: "Players", path: "/history/players" },
      { name: "Teams", path: "/history/teams" },
    ],
  },
];

const superAdminItems: NavItem[] = [
  {
    icon: <GroupIcon />,
    name: "Public Demo",
    path: "/admin/public-demo",
  },
  {
    icon: <GroupIcon />,
    name: "User Permissions",
    path: "/admin/user-permissions",
  },
];

const menuPermissionByPath: Record<string, string[]> = {
  "/": ["DASHBOARD"],
  "/teams": ["TEAMS"],
  "/player-distribution": ["TEAMS"],
  "/players": ["PLAYERS"],
  "/global-players": ["GLOBAL_PLAYERS"],
  "/local-players": ["LOCAL_PLAYERS"],
  "/player-registrations": ["PLAYER_REGISTRATIONS"],
  "/series": ["SERIES"],
  "/matches": ["MATCHES"],

  "/matches/upcoming": ["MATCH_CENTER", "MATCHES", "PLAYERS", "MATCH_PREPARATION"],
  "/matches/live": ["MATCH_CENTER", "MATCHES", "LIVE_SCORING"],
  "/matches/history": ["HISTORY", "SCORECARDS"],
  "/matches/performance-points": ["MATCH_CENTER"],

  "/live-scoring": ["LIVE_SCORING", "MATCHES"],
  "/scorecards": ["SCORECARDS", "MATCHES"],

  "/statistics/batting": ["STATISTICS", "LEADERBOARDS"],
  "/statistics/bowling": ["STATISTICS", "LEADERBOARDS"],
  "/statistics/fielding": ["STATISTICS", "LEADERBOARDS"],
  "/statistics/leaderboards": ["STATISTICS", "LEADERBOARDS"],

  "/history/matches": ["HISTORY", "SCORECARDS"],
  "/history/players": ["HISTORY", "PLAYERS"],
  "/history/teams": ["HISTORY", "TEAMS"],
};

const AppSidebar: React.FC = () => {
  const { isExpanded, isMobileOpen, isHovered, setIsHovered } = useSidebar();
  const location = useLocation();
  const { user } = useAuth();
  const { hasPermission, loading: permissionsLoading } = usePermissions();
  const isStandardTrialAdmin =
    user?.role === "PLAYER" && user.standardTrial?.active === true;
  const isAdmin =
    (user?.role === "ADMIN" && user.adminAccess?.active === true)
    || isStandardTrialAdmin;
  const isSuperAdmin = user?.role === "SUPER_ADMIN";
  const useAdminNavigation =
    user?.role !== "PLAYER" || isStandardTrialAdmin;

  const canSeePath = (path: string): boolean => {
    if (path === "/series/explore") {
      return true;
    }

    if (permissionsLoading) {
      return false;
    }

    if (user?.demoAccount && path === "/player-registrations") {
      return false;
    }

    if (
      path === "/admin/user-permissions" ||
      path === "/admin/public-demo"
    ) {
      return isSuperAdmin;
    }

    if (path === "/profile") {
      return true;
    }

    if (path === "/admin/users") {
      return isSuperAdmin;
    }

    if (
      path === "/player-registrations" &&
      !isAdmin &&
      !isSuperAdmin
    ) {
      return false;
    }

    const requiredModules = menuPermissionByPath[path];

    return requiredModules
      ? requiredModules.every((moduleKey) => hasPermission(moduleKey, "VIEW"))
      : false;
  };

  const [openSubmenu, setOpenSubmenu] = useState<{
    type: "main" | "others" | "superAdmin";
    index: number;
  } | null>(null);
  const [subMenuHeight, setSubMenuHeight] = useState<Record<string, number>>(
    {}
  );
  const subMenuRefs = useRef<Record<string, HTMLDivElement | null>>({});

  // const isActive = (path: string) => location.pathname === path;
  const isActive = useCallback(
    (path: string) => location.pathname === path,
    [location.pathname]
  );

  useEffect(() => {
    let submenuMatched = false;
    ["main", "others", "superAdmin"].forEach((menuType) => {
  const items =
    menuType === "main"
      ? navItems
      : menuType === "others"
        ? othersItems
        : superAdminItems;

      items.forEach((nav, index) => {
        if (nav.subItems) {
          nav.subItems.forEach((subItem) => {
            if (isActive(subItem.path)) {
              setOpenSubmenu({
                type: menuType as "main" | "others" | "superAdmin",
                index,
              });
              submenuMatched = true;
            }
          });
        }
      });
    });

    if (!submenuMatched) {
      setOpenSubmenu(null);
    }
  }, [location, isActive]);

  useEffect(() => {
    if (openSubmenu !== null) {
      const key = `${openSubmenu.type}-${openSubmenu.index}`;
      if (subMenuRefs.current[key]) {
        setSubMenuHeight((prevHeights) => ({
          ...prevHeights,
          [key]: subMenuRefs.current[key]?.scrollHeight || 0,
        }));
      }
    }
  }, [openSubmenu]);

  const handleSubmenuToggle = (index: number, menuType: "main" | "others" | "superAdmin") => {
    setOpenSubmenu((prevOpenSubmenu) => {
      if (
        prevOpenSubmenu &&
        prevOpenSubmenu.type === menuType &&
        prevOpenSubmenu.index === index
      ) {
        return null;
      }
      return { type: menuType, index };
    });
  };

  const renderMenuItems = (
    items: NavItem[],
    menuType: "main" | "others" | "superAdmin"
  ) => (
    <ul className="flex flex-col gap-4">
      {items.map((nav, index) => {
  if (nav.path && !canSeePath(nav.path)) {
    return null;
  }

  const visibleSubItems = nav.subItems
    ? nav.subItems.filter((subItem) => canSeePath(subItem.path))
    : [];

  if (nav.subItems && visibleSubItems.length === 0) {
    return null;
  }

        return (
          <li key={nav.name}>
            {nav.subItems ? (
              <button
                onClick={() => handleSubmenuToggle(index, menuType)}
                className={`menu-item group ${
                  openSubmenu?.type === menuType &&
                  openSubmenu?.index === index
                    ? "menu-item-active"
                    : "menu-item-inactive"
                } cursor-pointer ${
                  !isExpanded && !isHovered
                    ? "lg:justify-center"
                    : "lg:justify-start"
                }`}
              >
                <span
                  className={`menu-item-icon-size ${
                    openSubmenu?.type === menuType &&
                    openSubmenu?.index === index
                      ? "menu-item-icon-active"
                      : "menu-item-icon-inactive"
                  }`}
                >
                  {nav.icon}
                </span>

                {(isExpanded || isHovered || isMobileOpen) && (
                  <span className="menu-item-text">
                    {nav.name}
                  </span>
                )}

                {(isExpanded || isHovered || isMobileOpen) && (
                  <ChevronDownIcon
                    className={`ml-auto w-5 h-5 transition-transform duration-200 ${
                      openSubmenu?.type === menuType &&
                      openSubmenu?.index === index
                        ? "rotate-180 text-brand-500"
                        : ""
                    }`}
                  />
                )}
              </button>
            ) : (
              nav.path && (
                <Link
                  to={nav.path}
                  className={`menu-item group ${
                    isActive(nav.path)
                      ? "menu-item-active"
                      : "menu-item-inactive"
                  }`}
                >
                  <span
                    className={`menu-item-icon-size ${
                      isActive(nav.path)
                        ? "menu-item-icon-active"
                        : "menu-item-icon-inactive"
                    }`}
                  >
                    {nav.icon}
                  </span>

                  {(isExpanded || isHovered || isMobileOpen) && (
                    <span className="menu-item-text">
                      {nav.name}
                    </span>
                  )}
                </Link>
              )
            )}

            {nav.subItems &&
              (isExpanded || isHovered || isMobileOpen) && (
                <div
                  ref={(el) => {
                    subMenuRefs.current[`${menuType}-${index}`] = el;
                  }}
                  className="overflow-hidden transition-all duration-300"
                  style={{
                    height:
                      openSubmenu?.type === menuType &&
                      openSubmenu?.index === index
                        ? `${subMenuHeight[`${menuType}-${index}`]}px`
                        : "0px",
                  }}
                >
                  <ul className="mt-2 space-y-1 ml-9">
                    {visibleSubItems.map((subItem) => (
                      <li key={subItem.name}>
                        <Link
                          to={subItem.path}
                          className={`menu-dropdown-item ${
                            isActive(subItem.path)
                              ? "menu-dropdown-item-active"
                              : "menu-dropdown-item-inactive"
                          }`}
                        >
                          {subItem.name}

                          <span className="flex items-center gap-1 ml-auto">
                            {subItem.new && (
                              <span
                                className={`ml-auto ${
                                  isActive(subItem.path)
                                    ? "menu-dropdown-badge-active"
                                    : "menu-dropdown-badge-inactive"
                                } menu-dropdown-badge`}
                              >
                                new
                              </span>
                            )}

                            {subItem.pro && (
                              <span
                                className={`ml-auto ${
                                  isActive(subItem.path)
                                    ? "menu-dropdown-badge-active"
                                    : "menu-dropdown-badge-inactive"
                                } menu-dropdown-badge`}
                              >
                                pro
                              </span>
                            )}
                          </span>
                        </Link>
                      </li>
                    ))}
                  </ul>
                </div>
              )}
          </li>
        );
      })}
    </ul>
  );

  return (
    <aside
      className={`fixed mt-16 flex flex-col lg:mt-0 top-0 px-5 left-0 bg-white dark:bg-gray-900 dark:border-gray-800 text-gray-900 h-screen transition-all duration-300 ease-in-out z-50 border-r border-gray-200 
        ${
          isExpanded || isMobileOpen
            ? "w-[290px]"
            : isHovered
            ? "w-[290px]"
            : "w-[90px]"
        }
        ${isMobileOpen ? "translate-x-0" : "-translate-x-full"}
        lg:translate-x-0`}
      onMouseEnter={() => !isExpanded && setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
    >
      <div
        className={`py-8 flex ${
          !isExpanded && !isHovered ? "lg:justify-center" : "justify-start"
        }`}
      >
        <Link to="/">
          {isExpanded || isHovered || isMobileOpen ? (
            <>
              <img
                className="dark:hidden"
                src="/images/logo/cricklocal-logo-light.png"
                alt="Logo"
                width={150}
                height={40}
              />
              <img
                className="hidden dark:block"
                src="/images/logo/cricklocal-logo-dark.png"
                alt="Logo"
                width={150}
                height={40}
              />
            </>
          ) : (
            <img
            src="/images/logo/cricklocal-app-icon-light.png"
            alt="CrickLocal"
            width={36}
            height={36}
            className="object-contain"
            />
          )}
        </Link>
      </div>
      <div className="flex flex-col overflow-y-auto duration-300 ease-linear no-scrollbar">
        <nav className="mb-6">
          <div className="flex flex-col gap-4">
            <div>
              <h2
                className={`mb-4 text-xs uppercase flex leading-[20px] text-gray-400 ${
                  !isExpanded && !isHovered
                    ? "lg:justify-center"
                    : "justify-start"
                }`}
              >
                {isExpanded || isHovered || isMobileOpen ? (
                  "Menu"
                ) : (
                  <HorizontaLDots className="size-6" />
                )}
              </h2>
              {renderMenuItems(
                useAdminNavigation ? navItems : playerNavItems,
                "main",
              )}
            </div>
            {useAdminNavigation && <div className="">
              <h2
                className={`mb-4 text-xs uppercase flex leading-[20px] text-gray-400 ${
                  !isExpanded && !isHovered
                    ? "lg:justify-center"
                    : "justify-start"
                }`}
              >
                {isExpanded || isHovered || isMobileOpen ? (
                  "Others"
                ) : (
                  <HorizontaLDots />
                )}
              </h2>
              {renderMenuItems(othersItems, "others")}
            </div>}
            {isSuperAdmin && (
            <div className="mt-6">
              <h2
                className={`mb-4 text-xs uppercase flex leading-[20px] text-gray-400 ${
                  !isExpanded && !isHovered
                    ? "lg:justify-center"
                    : "justify-start"
                }`}
              >
                {isExpanded || isHovered || isMobileOpen ? (
                  "Super Admin"
                ) : (
                  <HorizontaLDots />
                )}
              </h2>

              {renderMenuItems(superAdminItems, "superAdmin")}
            </div>
          )}
          </div>
        </nav>
        {useAdminNavigation && (isExpanded || isHovered || isMobileOpen ? <SidebarWidget /> : null)}
      </div>
    </aside>
  );
};

export default AppSidebar;
